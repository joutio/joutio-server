package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;

/** Appariés, les deux joueurs viennent d'être là et ont demandé à jouer tout de suite. */
class MatchmakingRoomRules extends StandardRoomRules {

    @Override
    public Instant expiresAt(Instant createdAt) {
        return createdAt.plus(Duration.ofSeconds(10));
    }

    @Override
    public Instant startsAt(Instant bothThereAt) {
        return bothThereAt;
    }
}
