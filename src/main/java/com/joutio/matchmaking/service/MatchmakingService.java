package com.joutio.matchmaking.service;

import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.matchmaking.aggregate.Matchmaking;
import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.problem.MatchmakingProblem.MatchmakingNotFound;
import com.joutio.matchmaking.problem.MatchmakingProblem.PlayerNotInMatchmaking;
import com.joutio.matchmaking.repository.Matchmakings;
import com.joutio.matchmaking.valueobject.EndedRules;
import com.joutio.matchmaking.valueobject.MatchmakingRules;
import com.joutio.matchmaking.valueobject.MatchmakingStatus;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.presence.event.VisitEvent.PlayerWentOffline;
import com.joutio.presence.service.VisitService;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.shared.exception.ConcurrentChange;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.event.TopicEvent.TopicDeleted;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.problem.TopicProblem.TopicUnavailable;
import com.joutio.topic.service.TopicService;
import java.time.Clock;
import java.time.Instant;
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
public class MatchmakingService {

    private final Matchmakings matchmakings;
    private final QuickMatchService quickMatches;
    private final RoomService rooms;
    private final GamePreparationService preparation;
    private final PlayerRatingService ratings;
    private final BlockService blocks;
    private final TopicService topics;
    private final VisitService visits;
    private final Clock clock;

    /** Sans sujet, la recherche est au hasard. */
    public MatchmakingIdentifier create(PlayerIdentifier player, @Nullable TopicIdentifier topic) {
        PlayedTopic played = topic == null ? null : PlayedTopic.of(published(topic));
        return matchmakings.save(new Matchmaking(player, played, ratings.of(player).getRating(), clock.instant())).getId();
    }

    /**
     * L'écran de la recherche est affiché : elle démarre et le joueur devient appariable. Sa partie rapide se ferme ; si personne n'est là, les
     * absents qui pourraient jouer avec lui sont prévenus. La rappeler ne change rien.
     */
    public void start(MatchmakingIdentifier id, PlayerIdentifier player) {
        Matchmaking search = own(id, player);
        boolean unstarted = search.getStatus() == MatchmakingStatus.PREPARING || search.getStatus() == MatchmakingStatus.CANCELLED;
        if (unstarted && search.getTopic() != null) {
            published(search.getTopic().getId());
        }
        if (unstarted) {
            quickMatches.close(player);
        }
        matchmakings.save(search.start(clock.instant()));
        pair(search);
        if (unstarted && search.searching(clock.instant())) {
            quickMatches.call(player, search.getTopic(), search.getRating());
        }
    }

    public void cancel(MatchmakingIdentifier id, PlayerIdentifier player) {
        matchmakings.save(own(id, player).cancel(clock.instant()));
    }

    /**
     * Un joueur choisit une recherche en cours : leur salon s'ouvre aussitôt. Deux choix simultanés : le second trouve une version plus
     * récente, recommence, et voit la place prise. Son propre choix répété rend le même salon. Sa partie rapide se ferme.
     */
    public RoomIdentifier choose(MatchmakingIdentifier id, PlayerIdentifier player) {
        Instant now = clock.instant();
        Matchmaking search = matchmakings.findById(id).filter(it -> !blocks.between(player, it.getPlayer().getId())).orElseThrow(MatchmakingNotFound::new);
        if (search.matchedWith(player)) {
            return search.getRoom().getId();
        }
        PlayerIdentifier searcher = search.requireOpenTo(player, now).getPlayer().getId();
        PlayedTopic played = preparation.topic(search.getTopic(), List.of(searcher, player)).orElseThrow(TopicUnavailable::new);
        RoomIdentifier room = rooms.open(played.topicId(), RoomOrigin.MATCHMAKING, searcher, player, null);
        matchmakings.save(search.match(player, played, room, now));
        quickMatches.close(player);
        return room;
    }

    /** Les recherches que ce joueur peut choisir, de l'Elo le plus proche au plus éloigné : ni joueur bloqué, ni sujet sans questions dans leurs langues. */
    @Transactional(readOnly = true)
    public List<Matchmaking> open(PlayerIdentifier player, int limit) {
        return matchmakings.findOthers(Association.forId(player), ratings.of(player).getRating(), clock.instant()).stream()
                .filter(it -> !blocks.between(player, it.getPlayer().getId()))
                .filter(it -> preparation.topic(it.getTopic(), List.of(it.getPlayer().getId(), player)).isPresent())
                .limit(limit)
                .toList();
    }

    /** Combien de joueurs attendent un adversaire, en cherchant ou avec une partie rapide. */
    @Transactional(readOnly = true)
    public int waiting() {
        return matchmakings.countSearching(clock.instant()) + quickMatches.count();
    }

    /** Essaie d'apparier cette recherche, ou la termine à son échéance. */
    void advance(MatchmakingIdentifier id) {
        matchmakings.findById(id).ifPresent(search -> {
            matchmakings.save(search.expire(clock.instant()));
            pair(search);
        });
    }

    @Transactional(readOnly = true)
    public Optional<Matchmaking> find(MatchmakingIdentifier id) {
        return matchmakings.findById(id);
    }

    @Transactional(readOnly = true)
    List<MatchmakingIdentifier> searching() {
        return matchmakings.findByStatus(MatchmakingStatus.SEARCHING).stream().map(Matchmaking::getId).toList();
    }

    /** Personne n'est apparié à un joueur parti : sa recherche s'arrête, sauf s'il est revenu entre-temps. */
    @ApplicationModuleListener
    void on(PlayerWentOffline event) {
        if (!visits.online(event.player())) {
            cancelAll(event.player());
        }
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        cancelAll(new PlayerIdentifier(event.account().id()));
    }

    @ApplicationModuleListener
    void on(TopicDeleted event) {
        Stream.of(MatchmakingStatus.PREPARING, MatchmakingStatus.SEARCHING)
                .flatMap(status -> matchmakings.findByStatusAndTopic(status, Association.forId(event.topic())).stream())
                .forEach(it -> matchmakings.save(it.cancel(clock.instant())));
    }

    @DomainEventHandler
    void on(MinuteHasPassed minute) {
        matchmakings.findByStatusAndCreatedAtBefore(MatchmakingStatus.PREPARING, MatchmakingRules.STANDARD.abandonedBefore(clock.instant()))
                .forEach(it -> matchmakings.save(it.cancel(clock.instant())));
        matchmakings.deleteEndedBefore(EndedRules.STANDARD.forgottenBefore(clock.instant()));
    }

    private void cancelAll(PlayerIdentifier player) {
        Stream.of(MatchmakingStatus.PREPARING, MatchmakingStatus.SEARCHING)
                .flatMap(status -> matchmakings.findByStatusAndPlayer(status, Association.forId(player)).stream())
                .forEach(it -> matchmakings.save(it.cancel(clock.instant())));
    }

    private Matchmaking own(MatchmakingIdentifier id, PlayerIdentifier player) {
        Matchmaking search = matchmakings.findById(id).orElseThrow(MatchmakingNotFound::new);
        if (!search.getPlayer().pointsTo(player)) {
            throw new PlayerNotInMatchmaking();
        }
        return search;
    }

    private Topic published(TopicIdentifier topic) {
        return topics.find(topic).filter(Topic::published).orElseThrow(TopicUnavailable::new);
    }

    /**
     * Avec une autre recherche, sinon avec une partie rapide. Deux essais simultanés sur la même recherche : le second trouve une version plus
     * récente, recommence, et la voit appariée.
     */
    private void pair(Matchmaking search) {
        Instant now = clock.instant();
        if (!search.searching(now)) {
            return;
        }
        PlayerIdentifier player = search.getPlayer().getId();
        opponents(search, now)
                .filter(it -> !blocks.between(player, it.getPlayer().getId()))
                .flatMap(other -> preparation.topic(search.getTopic() == null ? other.getTopic() : search.getTopic(), List.of(player, other.getPlayer().getId()))
                        .map(topic -> new Pairing(other, topic)).stream())
                .findFirst()
                .ifPresentOrElse(pairing -> {
                    Matchmaking other = pairing.other();
                    PlayerIdentifier opponent = other.getPlayer().getId();
                    RoomIdentifier room = rooms.open(pairing.topic().topicId(), RoomOrigin.MATCHMAKING, opponent, player, null);
                    matchmakings.save(other.match(player, pairing.topic(), room, now));
                    matchmakings.save(search.match(opponent, pairing.topic(), room, now));
                }, () -> quickMatches.meet(search).ifPresent(it -> matchmakings.save(search.match(it.opponent(), it.topic(), it.room(), now))));
    }

    /** À portée d'Elo : sur le même sujet ou au hasard, et n'importe quelle recherche pour celle qui est au hasard. */
    private Stream<Matchmaking> opponents(Matchmaking search, Instant now) {
        int gap = MatchmakingRules.STANDARD.ratingGap();
        return search.getTopic() == null
                ? matchmakings.findOthers(search.getPlayer(), search.getRating(), now).stream().filter(it -> Math.abs(it.getRating() - search.getRating()) <= gap)
                : matchmakings.findOpponents(search.getTopic(), search.getPlayer(), search.getRating(), gap, now).stream();
    }

    private record Pairing(Matchmaking other, PlayedTopic topic) {}
}
