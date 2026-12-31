package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;

/** Un défi ou une revanche acceptés : le défi a déjà eu son plafond. */
class StandardRoomRules implements RoomRules {

    private static final Duration OPEN = Duration.ofDays(1);
    /** L'arrivée du second joueur à l'écran, puis 3 s pour annuler. */
    private static final Duration BEFORE_START = Duration.ofSeconds(4);
    private static final Duration BETWEEN_REMINDERS = Duration.ofSeconds(10);

    @Override
    public Instant expiresAt(Instant createdAt) {
        return createdAt.plus(OPEN);
    }

    @Override
    public Instant startsAt(Instant bothThereAt) {
        return bothThereAt.plus(BEFORE_START);
    }

    @Override
    public Instant remindableAt(Instant calledAt) {
        return calledAt.plus(BETWEEN_REMINDERS);
    }

    @Override
    public Quota quota() {
        return Quota.UNLIMITED;
    }
}
