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
    private final RoomService rooms;
    private final GamePreparationService preparation;
    private final PlayerRatingService ratings;
    private final BlockService blocks;
    private final TopicService topics;
    private final VisitService visits;
    private final Clock clock;

    public MatchmakingIdentifier create(PlayerIdentifier player, TopicIdentifier topic) {
        PlayedTopic played = PlayedTopic.of(published(topic));
        return matchmakings.save(new Matchmaking(player, played, ratings.of(player).getRating(), clock.instant())).getId();
    }

    /** L'écran de la recherche est affiché : elle démarre et le joueur devient appariable. La rappeler ne change rien. */
    public void start(MatchmakingIdentifier id, PlayerIdentifier player) {
        Matchmaking search = own(id, player);
        if (search.getStatus() == MatchmakingStatus.PREPARING || search.getStatus() == MatchmakingStatus.CANCELLED) {
            published(search.getTopic().getId());
        }
        matchmakings.save(search.start(clock.instant()));
        pair(search);
    }

    public void cancel(MatchmakingIdentifier id, PlayerIdentifier player) {
        matchmakings.save(own(id, player).cancel(clock.instant()));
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

    /** Deux essais simultanés sur la même recherche : le second trouve une version plus récente, recommence, et la voit appariée. */
    private void pair(Matchmaking search) {
        Instant now = clock.instant();
        if (!search.searching(now)) {
            return;
        }
        PlayerIdentifier player = search.getPlayer().getId();
        TopicIdentifier topic = search.getTopic().getId();
        matchmakings.findOpponents(search.getTopic(), search.getPlayer(), search.getRating(), MatchmakingRules.STANDARD.ratingGap(), now).stream()
                .filter(it -> !blocks.between(player, it.getPlayer().getId()) && preparation.playable(topic, List.of(player, it.getPlayer().getId())))
                .findFirst()
                .ifPresent(other -> {
                    PlayerIdentifier opponent = other.getPlayer().getId();
                    RoomIdentifier room = rooms.open(topic, RoomOrigin.MATCHMAKING, opponent, player, null);
                    matchmakings.save(other.match(player, room, now));
                    matchmakings.save(search.match(opponent, room, now));
                });
    }
}
