package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardMatchmakingRules implements MatchmakingRules {

    private static final Duration SEARCH = Duration.ofSeconds(10);
    private static final Duration PREPARATION = Duration.ofMinutes(1);
    private static final int RATING_GAP = 400;

    @Override
    public int ratingGap() {
        return RATING_GAP;
    }

    @Override
    public Instant deadlineAt(Instant startedAt) {
        return startedAt.plus(SEARCH);
    }

    @Override
    public Instant startedAt(Instant deadlineAt) {
        return deadlineAt.minus(SEARCH);
    }

    @Override
    public Instant abandonedBefore(Instant now) {
        return now.minus(PREPARATION);
    }
}
