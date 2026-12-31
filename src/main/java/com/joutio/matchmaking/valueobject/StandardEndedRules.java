package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardEndedRules implements EndedRules {

    private static final Duration KEPT = Duration.ofMinutes(2);

    @Override
    public Instant forgottenBefore(Instant now) {
        return now.minus(KEPT);
    }
}
