package com.joutio.matchmaking.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.problem.GameProblem.GameNotFound;
import com.joutio.game.service.GameService;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.matchmaking.aggregate.Challenge;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.repository.Challenges;
import com.joutio.matchmaking.valueobject.ChallengeStatus;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.player.event.BlockEvent.PlayerBlocked;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.matchmaking.problem.ChallengeProblem.ChallengeAlreadyPending;
import com.joutio.matchmaking.problem.ChallengeProblem.ChallengeNotFound;
import com.joutio.matchmaking.problem.ChallengeProblem.ChallengeQuotaExceeded;
import com.joutio.matchmaking.problem.ChallengeProblem.InvalidRematch;
import com.joutio.matchmaking.problem.ChallengeProblem.OpponentDeleted;
import com.joutio.matchmaking.problem.ChallengeProblem.OpponentSuspended;
import com.joutio.matchmaking.problem.ChallengeProblem.RematchNotAllowed;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.problem.PlayerProblem.PlayerNotFound;
import com.joutio.player.problem.PlayerProblem.PlayerUnavailable;
import com.joutio.player.service.BlockService;
import com.joutio.player.service.PlayerService;
import com.joutio.shared.exception.ConcurrentChange;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.event.TopicEvent.TopicDeleted;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.problem.TopicProblem.TopicUnavailable;
import com.joutio.topic.service.TopicService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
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
public class ChallengeService {

    private static final int FREE = 5;
    private static final int PREMIUM = 20;

    private final Challenges challenges;
    private final RoomService rooms;
    private final AccountService accounts;
    private final PlayerService players;
    private final BlockService blocks;
    private final TopicService topics;
    private final GameService games;
    private final Clock clock;

    public ChallengeIdentifier issue(PlayerIdentifier issuer, PlayerIdentifier opponent, TopicIdentifier topic, @Nullable GameIdentifier rematchOf) {
        Challenge challenge = new Challenge(issuer, opponent, topic, rematchOf, clock.instant());
        requireChallengeable(opponent);
        if (topics.find(topic).filter(Topic::published).isEmpty()) {
            throw new TopicUnavailable();
        }
        if (blocks.between(issuer, opponent)) {
            throw new PlayerUnavailable();
        }
        if (rematchOf != null) {
            requireRematch(rematchOf, issuer, opponent);
        }
        List<Challenge> pending = pending(issuer);
        if (pending.stream().anyMatch(it -> it.getTopic().pointsTo(topic) && (it.getOpponent().pointsTo(opponent) || it.getIssuer().pointsTo(opponent)))) {
            throw new ChallengeAlreadyPending();
        }
        int limit = accounts.premium(new AccountIdentifier(issuer.id())) ? PREMIUM : FREE;
        if (pending.stream().filter(it -> it.getIssuer().pointsTo(issuer)).count() >= limit) {
            throw new ChallengeQuotaExceeded(limit, PREMIUM);
        }
        return challenges.save(challenge).getId();
    }

    /** Accepter ouvre le salon des deux joueurs, dans la même transaction. */
    public void accept(ChallengeIdentifier id, PlayerIdentifier player) {
        change(id, challenge -> {
            challenge.requireOpponent(player);
            if (challenge.getStatus() == ChallengeStatus.ROOM_OPENED) {
                return challenge;
            }
            challenge.requirePending(clock.instant());
            return challenge.accept(rooms.open(challenge.getTopic().getId(), challenge.getRematchOf() == null ? RoomOrigin.CHALLENGE : RoomOrigin.REMATCH,
                    challenge.getIssuer().getId(), challenge.getOpponent().getId(), null), clock.instant());
        });
    }

    public void decline(ChallengeIdentifier id, PlayerIdentifier player) {
        change(id, challenge -> challenge.decline(player, clock.instant()));
    }

    public void remind(ChallengeIdentifier id, PlayerIdentifier player) {
        change(id, challenge -> challenge.remind(player, clock.instant()));
    }

    public void cancel(ChallengeIdentifier id, PlayerIdentifier player) {
        change(id, challenge -> challenge.cancel(player, clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<Challenge> pending(PlayerIdentifier player) {
        return challenges.findByStatusAndPlayer(ChallengeStatus.PENDING, Association.forId(player));
    }

    /** Une page des défis reçus qui attendent sa réponse. */
    @Transactional(readOnly = true)
    public Page<Challenge> received(PlayerIdentifier player, Pageable page) {
        return challenges.findByStatusAndOpponent(ChallengeStatus.PENDING, Association.forId(player), page);
    }

    /** La revanche reçue la plus récente qui attend encore sa réponse. */
    @Transactional(readOnly = true)
    public Optional<Challenge> latestRematch(PlayerIdentifier player) {
        return challenges.findFirstByStatusAndOpponentAndRematchOfNotNullAndExpiresAtAfterOrderByCreatedAtDesc(
                ChallengeStatus.PENDING, Association.forId(player), clock.instant());
    }

    /** Ses défis en attente de réponse : le plus haut plan n'en permet pas davantage. */
    @Transactional(readOnly = true)
    public List<Challenge> sent(PlayerIdentifier player) {
        return challenges.findTop20ByStatusAndIssuerOrderByCreatedAtDesc(ChallengeStatus.PENDING, Association.forId(player));
    }

    /** Les défis acceptés des deux côtés, jusqu'à leur purge, les plus récemment acceptés d'abord. */
    @Transactional(readOnly = true)
    public List<Challenge> accepted(PlayerIdentifier player) {
        return Stream.concat(
                        challenges.findTop20ByStatusAndOpponentOrderByEndedAtDesc(ChallengeStatus.ROOM_OPENED, Association.forId(player)).stream(),
                        challenges.findTop20ByStatusAndIssuerOrderByEndedAtDesc(ChallengeStatus.ROOM_OPENED, Association.forId(player)).stream())
                .sorted(Comparator.comparing(Challenge::getEndedAt).reversed())
                .toList();
    }

    @ApplicationModuleListener
    void on(PlayerBlocked event) {
        pending(event.blocker()).stream()
                .filter(it -> it.getIssuer().pointsTo(event.blocked()) || it.getOpponent().pointsTo(event.blocked()))
                .forEach(it -> challenges.save(it.cancel(clock.instant())));
    }

    @ApplicationModuleListener
    void on(AccountSuspended event) {
        pending(new PlayerIdentifier(event.account().id())).forEach(it -> challenges.save(it.cancel(clock.instant())));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        pending(new PlayerIdentifier(event.account().id())).forEach(it -> challenges.save(it.cancel(clock.instant())));
    }

    @ApplicationModuleListener
    void on(TopicDeleted event) {
        challenges.findByStatusAndTopic(ChallengeStatus.PENDING, Association.forId(event.topic()))
                .forEach(it -> challenges.save(it.cancel(clock.instant())));
    }

    @Transactional(readOnly = true)
    List<ChallengeIdentifier> overdue() {
        return challenges.findByStatusAndExpiresAtBefore(ChallengeStatus.PENDING, clock.instant()).stream().map(Challenge::getId).toList();
    }

    void expire(ChallengeIdentifier id) {
        challenges.findById(id).ifPresent(it -> challenges.save(it.expire(clock.instant())));
    }

    @DomainEventHandler
    void on(MinuteHasPassed minute) {
        challenges.deleteEndedBefore(clock.instant().minus(Duration.ofMinutes(2)));
    }

    private void requireChallengeable(PlayerIdentifier opponent) {
        if (accounts.find(new AccountIdentifier(opponent.id())).isEmpty()) {
            throw new PlayerNotFound();
        }
        if (players.find(opponent).isEmpty()) {
            throw new OpponentDeleted();
        }
        if (accounts.suspension(new AccountIdentifier(opponent.id())).isPresent()) {
            throw new OpponentSuspended();
        }
    }

    private void requireRematch(GameIdentifier id, PlayerIdentifier issuer, PlayerIdentifier opponent) {
        Game game = games.find(id).orElseThrow(GameNotFound::new);
        if (!game.players().contains(issuer)) {
            throw new RematchNotAllowed();
        }
        if (game.getBot() != null || !game.players().contains(opponent)) {
            throw new InvalidRematch();
        }
    }

    private void change(ChallengeIdentifier id, UnaryOperator<Challenge> change) {
        challenges.save(change.apply(challenges.findById(id).orElseThrow(ChallengeNotFound::new)));
    }
}
