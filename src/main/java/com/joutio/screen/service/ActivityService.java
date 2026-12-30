package com.joutio.screen.service;

import com.joutio.game.event.GameEvent.GameCancelled;
import com.joutio.game.event.GameEvent.GameEnded;
import com.joutio.game.service.GameService;
import com.joutio.identity.event.AccountEvent.AccountRegistered;
import com.joutio.matchmaking.event.ChallengeEvent;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeAccepted;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeCancelled;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeDeclined;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeExpired;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeIssued;
import com.joutio.matchmaking.event.MatchmakingEvent;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingCancelled;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingExpired;
import com.joutio.matchmaking.event.MatchmakingEvent.MatchmakingMatched;
import com.joutio.presence.service.VisitService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.moments.MinuteHasPassed;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * L'activité du jeu, pour la supervision. Un fait est compté par l'instance qui l'a enregistré : les compteurs s'additionnent.
 * Une présence se lit en base chaque minute, la même sur toutes les instances. Chaque compteur existe à 0 dès le démarrage, sinon
 * Prometheus ne verrait pas le premier fait.
 */
@Service
class ActivityService {

    private static final Duration ACTIVE = Duration.ofDays(1);

    private final VisitService visits;
    private final GameService games;
    private final Clock clock;
    private final AtomicInteger online;
    private final AtomicInteger active;
    private final AtomicInteger running;
    private final Counter registrations;
    private final Counter duels;
    private final Counter trainings;
    private final Counter cancelledGames;
    private final Counter issued;
    private final Counter accepted;
    private final Counter declined;
    private final Counter cancelledChallenges;
    private final Counter expiredChallenges;
    private final Counter matched;
    private final Counter cancelledSearches;
    private final Counter expiredSearches;

    ActivityService(VisitService visits, GameService games, Clock clock, MeterRegistry meters) {
        this.visits = visits;
        this.games = games;
        this.clock = clock;
        this.online = meters.gauge("joutio.players.online", new AtomicInteger());
        this.active = meters.gauge("joutio.players.active", new AtomicInteger());
        this.running = meters.gauge("joutio.games.running", new AtomicInteger());
        this.registrations = meters.counter("joutio.accounts.registered");
        this.duels = meters.counter("joutio.games", "outcome", "ended", "opponent", "player");
        this.trainings = meters.counter("joutio.games", "outcome", "ended", "opponent", "bot");
        this.cancelledGames = meters.counter("joutio.games", "outcome", "cancelled", "opponent", "any");
        this.issued = meters.counter("joutio.challenges", "outcome", "issued");
        this.accepted = meters.counter("joutio.challenges", "outcome", "accepted");
        this.declined = meters.counter("joutio.challenges", "outcome", "declined");
        this.cancelledChallenges = meters.counter("joutio.challenges", "outcome", "cancelled");
        this.expiredChallenges = meters.counter("joutio.challenges", "outcome", "expired");
        this.matched = meters.counter("joutio.searches", "outcome", "matched");
        this.cancelledSearches = meters.counter("joutio.searches", "outcome", "cancelled");
        this.expiredSearches = meters.counter("joutio.searches", "outcome", "expired");
    }

    @DomainEventHandler
    void on(MinuteHasPassed minute) {
        online.set(visits.online());
        active.set(visits.seenSince(clock.instant().minus(ACTIVE)));
        running.set(games.running());
    }

    @Async
    @TransactionalEventListener
    void on(AccountRegistered event) {
        registrations.increment();
    }

    @Async
    @TransactionalEventListener
    void on(GameEnded event) {
        (event.bot() == null ? duels : trainings).increment();
    }

    @Async
    @TransactionalEventListener
    void on(GameCancelled event) {
        cancelledGames.increment();
    }

    @Async
    @TransactionalEventListener
    void on(ChallengeEvent event) {
        switch (event) {
            case ChallengeIssued _ -> issued.increment();
            case ChallengeAccepted _ -> accepted.increment();
            case ChallengeDeclined _ -> declined.increment();
            case ChallengeCancelled _ -> cancelledChallenges.increment();
            case ChallengeExpired _ -> expiredChallenges.increment();
            default -> { }
        }
    }

    @Async
    @TransactionalEventListener
    void on(MatchmakingEvent event) {
        switch (event) {
            case MatchmakingMatched _ -> matched.increment();
            case MatchmakingCancelled _ -> cancelledSearches.increment();
            case MatchmakingExpired _ -> expiredSearches.increment();
            default -> { }
        }
    }
}
