package com.joutio.matchmaking.valueobject;

import java.time.Instant;

/** Le robot est toujours là : la partie part dès que le joueur entre. */
class BotRoomRules extends StandardRoomRules {

    @Override
    public Instant startsAt(Instant bothThereAt) {
        return bothThereAt;
    }

    @Override
    public Quota quota() {
        return new Quota(5, 5);
    }
}
