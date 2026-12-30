package com.joutio.matchmaking.event;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

/** Ce qui arrive à un défi. */
public sealed interface ChallengeEvent extends DomainEvent {

    ChallengeIdentifier challenge();

    PlayerIdentifier issuer();

    PlayerIdentifier opponent();

    /** {@code rematchOf} : la partie dont ce défi est la revanche. */
    record ChallengeIssued(ChallengeIdentifier challenge, PlayerIdentifier issuer, PlayerIdentifier opponent, TopicIdentifier topic, @Nullable GameIdentifier rematchOf, Instant expiresAt, Instant issuedAt) implements ChallengeEvent {}

    record ChallengeReminded(ChallengeIdentifier challenge, PlayerIdentifier issuer, PlayerIdentifier opponent, TopicIdentifier topic, @Nullable GameIdentifier rematchOf, Instant expiresAt, Instant remindedAt) implements ChallengeEvent {}

    record ChallengeAccepted(ChallengeIdentifier challenge, PlayerIdentifier issuer, PlayerIdentifier opponent, TopicIdentifier topic, RoomIdentifier room, Instant acceptedAt) implements ChallengeEvent {}

    record ChallengeDeclined(ChallengeIdentifier challenge, PlayerIdentifier issuer, PlayerIdentifier opponent, TopicIdentifier topic, Instant declinedAt) implements ChallengeEvent {}

    record ChallengeCancelled(ChallengeIdentifier challenge, PlayerIdentifier issuer, PlayerIdentifier opponent) implements ChallengeEvent {}

    record ChallengeExpired(ChallengeIdentifier challenge, PlayerIdentifier issuer, PlayerIdentifier opponent) implements ChallengeEvent {}
}
