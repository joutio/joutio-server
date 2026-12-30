package com.joutio.matchmaking.aggregate;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeAccepted;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeCancelled;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeDeclined;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeExpired;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeIssued;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeReminded;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.ChallengeStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/** Un défi d'un joueur à un autre, ou la revanche d'une partie. Accepté, il ouvre leur salon. */
@Getter
public class Challenge extends AbstractAggregateRoot<Challenge> implements AggregateRoot<Challenge, ChallengeIdentifier> {

    private static final Duration ANSWER = Duration.ofDays(1);
    private static final Duration REMATCH_ANSWER = Duration.ofSeconds(10);
    private static final Duration REMINDER_COOLDOWN = Duration.ofMinutes(10);

    private final ChallengeIdentifier id;
    private final Association<Player, PlayerIdentifier> issuer;
    private final Association<Player, PlayerIdentifier> opponent;
    private final Association<Topic, TopicIdentifier> topic;
    private final @Nullable Association<Game, GameIdentifier> rematchOf;
    private @Enumerated(EnumType.STRING) ChallengeStatus status = ChallengeStatus.PENDING;
    private final Instant createdAt;
    private final Instant expiresAt;
    private Instant remindableAt;
    private @Nullable Instant endedAt;
    private @Nullable Association<Room, RoomIdentifier> room;
    private @Version Long version;

    public Challenge(PlayerIdentifier issuer, PlayerIdentifier opponent, TopicIdentifier topic, @Nullable GameIdentifier rematchOf, Instant now) {
        if (issuer.equals(opponent)) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:challenge:self", "A player cannot challenge themselves");
        }
        this.id = new ChallengeIdentifier(UUID.randomUUID());
        this.issuer = Association.forId(issuer);
        this.opponent = Association.forId(opponent);
        this.topic = Association.forId(topic);
        this.rematchOf = rematchOf == null ? null : Association.forId(rematchOf);
        this.createdAt = now;
        this.expiresAt = now.plus(rematchOf == null ? ANSWER : REMATCH_ANSWER);
        this.remindableAt = now.plus(REMINDER_COOLDOWN);
        registerEvent(new ChallengeIssued(id, issuer, opponent, topic, rematchOf, expiresAt, now));
    }

    public Challenge accept(RoomIdentifier room, Instant now) {
        settle(ChallengeStatus.ROOM_OPENED, now);
        this.room = Association.forId(room);
        registerEvent(new ChallengeAccepted(id, issuer.getId(), opponent.getId(), topic.getId(), room, now));
        return this;
    }

    public Challenge decline(PlayerIdentifier player, Instant now) {
        requireOpponent(player);
        if (status != ChallengeStatus.DECLINED) {
            requirePending(now);
            settle(ChallengeStatus.DECLINED, now);
            registerEvent(new ChallengeDeclined(id, issuer.getId(), opponent.getId(), topic.getId(), now));
        }
        return this;
    }

    public Challenge remind(PlayerIdentifier player, Instant now) {
        require(issuer, player);
        if (status == ChallengeStatus.PENDING) {
            if (now.isBefore(remindableAt)) {
                throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:challenge:reminderCooldown", "Next reminder possible at " + remindableAt, Map.of("remindableAt", remindableAt));
            }
            remindableAt = now.plus(REMINDER_COOLDOWN);
            registerEvent(new ChallengeReminded(id, issuer.getId(), opponent.getId(), topic.getId(), rematchOf == null ? null : rematchOf.getId(), expiresAt, now));
        }
        return this;
    }

    public Challenge cancel(PlayerIdentifier player, Instant now) {
        require(issuer, player);
        return cancel(now);
    }

    public Challenge cancel(Instant now) {
        if (status == ChallengeStatus.PENDING) {
            settle(ChallengeStatus.CANCELLED, now);
            registerEvent(new ChallengeCancelled(id, issuer.getId(), opponent.getId()));
        }
        return this;
    }

    public Challenge expire(Instant now) {
        if (status == ChallengeStatus.PENDING && !now.isBefore(expiresAt)) {
            settle(ChallengeStatus.EXPIRED, now);
            registerEvent(new ChallengeExpired(id, issuer.getId(), opponent.getId()));
        }
        return this;
    }

    public void requireOpponent(PlayerIdentifier player) {
        require(opponent, player);
    }

    public void requirePending(Instant now) {
        if (status != ChallengeStatus.PENDING || !now.isBefore(expiresAt)) {
            throw new Problem(HttpStatus.CONFLICT, "urn:joutio:challenge:notPending", "This challenge is no longer pending");
        }
    }

    private static void require(Association<Player, PlayerIdentifier> expected, PlayerIdentifier player) {
        if (!expected.pointsTo(player)) {
            throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:challenge:notAllowed", "This player cannot do this on this challenge");
        }
    }

    private void settle(ChallengeStatus status, Instant now) {
        this.status = status;
        this.endedAt = now;
    }
}
