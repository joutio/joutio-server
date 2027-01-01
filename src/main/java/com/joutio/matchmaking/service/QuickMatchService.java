package com.joutio.matchmaking.service;

import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.matchmaking.aggregate.Matchmaking;
import com.joutio.matchmaking.aggregate.QuickMatch;
import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.problem.QuickMatchProblem.QuickMatchNotFound;
import com.joutio.matchmaking.repository.QuickMatches;
import com.joutio.matchmaking.valueobject.Availability;
import com.joutio.matchmaking.valueobject.EndedRules;
import com.joutio.matchmaking.valueobject.QuickMatchRules;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.presence.event.VisitEvent.PlayerDisconnected;
import com.joutio.presence.service.VisitService;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.shared.exception.ConcurrentChange;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.event.TopicEvent.TopicDeleted;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.problem.TopicProblem.TopicUnavailable;
import com.joutio.topic.service.TopicService;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.modulith.moments.MinuteHasPassed;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class QuickMatchService {

    private final QuickMatches quickMatches;
    private final RoomService rooms;
    private final GamePreparationService preparation;
    private final PlayerRatingService ratings;
    private final BlockService blocks;
    private final TopicService topics;
    private final VisitService visits;
    private final Clock clock;

    /** Sur ce sujet, ou au hasard sans sujet ; les absents qui pourraient y jouer sont appelés. Déjà ouverte, elle change seulement de sujet. */
    public QuickMatchIdentifier open(PlayerIdentifier player, @Nullable TopicIdentifier topic) {
        if (topic != null && topics.find(topic).filter(Topic::published).isEmpty()) {
            throw new TopicUnavailable();
        }
        Optional<QuickMatch> current = of(player);
        if (current.isPresent()) {
            return quickMatches.save(current.get().changeTopic(topic)).getId();
        }
        QuickMatch opened = quickMatches.save(new QuickMatch(player, topic, rating(player), clock.instant()));
        call(player, opened.getTopic(), opened.getRating());
        return opened.getId();
    }

    /** Sans effet si le joueur n'en a pas, comme {@link #become}. */
    public void close(PlayerIdentifier player) {
        of(player).ifPresent(it -> quickMatches.save(it.close(clock.instant())));
    }

    public void become(PlayerIdentifier player, Availability availability) {
        of(player).ifPresent(it -> quickMatches.save(it.become(availability, rating(player))));
    }

    /**
     * Un joueur en rejoint un autre : leur salon s'ouvre aussitôt. Deux à la fois : le second trouve une version plus récente, recommence, et
     * voit la place prise. Rejoindre deux fois rend le même salon. La sienne se ferme.
     */
    public RoomIdentifier join(QuickMatchIdentifier id, PlayerIdentifier player) {
        QuickMatch joined = quickMatches.findById(id).filter(it -> !blocks.between(player, it.getPlayer().getId())).orElseThrow(QuickMatchNotFound::new);
        if (joined.joinedBy(player)) {
            return joined.getRoom().getId();
        }
        PlayerIdentifier opponent = joined.requireOpenTo(player).getPlayer().getId();
        PlayedTopic played = preparation.topic(joined.getTopic(), List.of(opponent, player)).orElseThrow(TopicUnavailable::new);
        // Lue avant d'écrire : deux joueurs qui se rejoignent ne s'attendent pas l'un l'autre.
        Optional<QuickMatch> own = of(player);
        RoomIdentifier room = start(joined, player, played);
        own.ifPresent(it -> quickMatches.save(it.close(clock.instant())));
        return room;
    }

    /** Une recherche rencontre un joueur présent à portée d'Elo, sur son sujet ou au hasard : leur salon s'ouvre. */
    Optional<Encounter> meet(Matchmaking search) {
        PlayerIdentifier player = search.getPlayer().getId();
        return playable(player, search.getTopic(), search.getRating(), Availability.PRESENT)
                .findFirst()
                .map(it -> new Encounter(it.quickMatch().getPlayer().getId(), it.topic(), start(it.quickMatch(), player, it.topic())));
    }

    /** Ce joueur attend un adversaire : les absents les plus proches qui pourraient jouer avec lui sont prévenus. */
    void call(PlayerIdentifier caller, @Nullable Association<Topic, TopicIdentifier> topic, int rating) {
        playable(caller, topic, rating, Availability.AWAY)
                .map(Playable::quickMatch)
                .filter(it -> it.getAnswerBefore() == null)
                .limit(QuickMatchRules.STANDARD.calls())
                .toList()
                .forEach(it -> quickMatches.save(it.call(caller, topic == null ? null : topic.getId(), clock.instant())));
    }

    /** Celles que ce joueur peut rejoindre, de l'Elo le plus proche au plus éloigné : ni joueur bloqué, ni sujet sans questions dans leurs langues. */
    @Transactional(readOnly = true)
    public List<QuickMatch> joinable(PlayerIdentifier player, int limit) {
        return others(player, rating(player), Availability.PRESENT)
                .filter(it -> preparation.topic(it.getTopic(), List.of(it.getPlayer().getId(), player)).isPresent())
                .limit(limit)
                .toList();
    }

    /** Combien peuvent être rejointes : leur joueur est présent. */
    @Transactional(readOnly = true)
    public int count() {
        return quickMatches.countByAvailabilityAndEndedAtIsNull(Availability.PRESENT);
    }

    /** Celle que ce joueur a ouverte. */
    @Transactional(readOnly = true)
    public Optional<QuickMatch> of(PlayerIdentifier player) {
        return quickMatches.findByPlayerAndEndedAtIsNull(Association.forId(player));
    }

    @Transactional(readOnly = true)
    public Optional<QuickMatch> find(QuickMatchIdentifier id) {
        return quickMatches.findById(id);
    }

    /** L'app est passée en arrière-plan sur son dernier appareil, sauf s'il est revenu entre-temps. */
    @ApplicationModuleListener
    void on(PlayerDisconnected event) {
        if (!visits.online(event.player())) {
            become(event.player(), Availability.AWAY);
        }
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        close(new PlayerIdentifier(event.account().id()));
    }

    @ApplicationModuleListener
    void on(TopicDeleted event) {
        quickMatches.findByTopicAndEndedAtIsNull(Association.forId(event.topic())).forEach(it -> quickMatches.save(it.close(clock.instant())));
    }

    /** Un appel resté sans réponse ferme la partie rapide. */
    @DomainEventHandler
    void on(MinuteHasPassed minute) {
        quickMatches.findByAnswerBeforeLessThanAndEndedAtIsNull(clock.instant()).forEach(it -> quickMatches.save(it.close(clock.instant())));
        quickMatches.deleteEndedBefore(EndedRules.STANDARD.forgottenBefore(clock.instant()));
    }

    private Stream<QuickMatch> others(PlayerIdentifier player, int rating, Availability availability) {
        return quickMatches.findOthers(Association.forId(player), availability, rating).stream().filter(it -> !blocks.between(player, it.getPlayer().getId()));
    }

    /** À portée d'Elo, sur le même sujet ou au hasard de l'un des deux, avec le sujet qu'ils joueraient. */
    private Stream<Playable> playable(PlayerIdentifier player, @Nullable Association<Topic, TopicIdentifier> topic, int rating, Availability availability) {
        return others(player, rating, availability)
                .filter(it -> Math.abs(it.getRating() - rating) <= QuickMatchRules.STANDARD.ratingGap())
                .filter(it -> topic == null || it.getTopic() == null || it.getTopic().equals(topic))
                .flatMap(it -> preparation.topic(topic == null ? it.getTopic() : topic, List.of(player, it.getPlayer().getId()))
                        .map(played -> new Playable(it, played)).stream());
    }

    private RoomIdentifier start(QuickMatch quickMatch, PlayerIdentifier opponent, PlayedTopic played) {
        RoomIdentifier room = rooms.open(played.topicId(), RoomOrigin.MATCHMAKING, quickMatch.getPlayer().getId(), opponent, null);
        quickMatches.save(quickMatch.join(opponent, played.topicId(), room, clock.instant()));
        return room;
    }

    private int rating(PlayerIdentifier player) {
        return ratings.of(player).getRating();
    }

    /** Le joueur rencontré par une recherche, leur sujet et leur salon. */
    record Encounter(PlayerIdentifier opponent, PlayedTopic topic, RoomIdentifier room) {}

    private record Playable(QuickMatch quickMatch, PlayedTopic topic) {}
}
