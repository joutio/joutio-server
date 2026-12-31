package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardChallengeRules implements ChallengeRules {

    private static final Duration TO_ANSWER = Duration.ofDays(1);
    private static final Duration BETWEEN_REMINDERS = Duration.ofMinutes(10);

    @Override
    public Instant expiresAt(Instant issuedAt) {
        return issuedAt.plus(TO_ANSWER);
    }

    @Override
    public Instant remindableAt(Instant remindedAt) {
        return remindedAt.plus(BETWEEN_REMINDERS);
    }

    @Override
    public Quota pending() {
        return new Quota(5, 20);
    }
}
