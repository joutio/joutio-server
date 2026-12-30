package com.joutio.matchmaking.event;

import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à une recherche d'adversaire ; {@code startedAt} mesure l'attente. */
public sealed interface MatchmakingEvent extends DomainEvent {

    MatchmakingIdentifier matchmaking();

    PlayerIdentifier player();

    Instant startedAt();

    /** La recherche court de {@code startedAt} à {@code deadlineAt} : sa durée se lit là, nulle part ailleurs. */
    record MatchmakingSearchStarted(MatchmakingIdentifier matchmaking, PlayerIdentifier player, Instant startedAt, Instant deadlineAt)
            implements MatchmakingEvent {}

    record MatchmakingMatched(MatchmakingIdentifier matchmaking, PlayerIdentifier player, Instant startedAt, RoomIdentifier room) implements MatchmakingEvent {}

    record MatchmakingCancelled(MatchmakingIdentifier matchmaking, PlayerIdentifier player, Instant startedAt) implements MatchmakingEvent {}

    record MatchmakingExpired(MatchmakingIdentifier matchmaking, PlayerIdentifier player, Instant startedAt) implements MatchmakingEvent {}
}
