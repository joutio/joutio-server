package com.joutio.screen.view;

import com.joutio.matchmaking.aggregate.Matchmaking;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.MatchmakingStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Ce qui bouge dans une recherche d'adversaire ; elle dure de {@code startedAt} à {@code deadlineAt}. */
public record MatchmakingState(MatchmakingStatus status, @Nullable Instant startedAt, @Nullable Instant deadlineAt,
                               @Nullable PlayerIdentifier opponentId, @Nullable RoomIdentifier roomId) {

    public static MatchmakingState of(Matchmaking search) {
        return new MatchmakingState(search.getStatus(), search.searchStartedAt(), search.getDeadlineAt(),
                search.getOpponent() == null ? null : search.getOpponent().getId(),
                search.getRoom() == null ? null : search.getRoom().getId());
    }
}
