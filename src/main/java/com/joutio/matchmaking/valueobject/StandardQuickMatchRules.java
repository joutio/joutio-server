package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardQuickMatchRules implements QuickMatchRules {

    private static final int CALLS = 5;
    private static final Duration TO_ANSWER = Duration.ofMinutes(5);

    @Override
    public int ratingGap() {
        return MatchmakingRules.STANDARD.ratingGap();
    }

    @Override
    public int calls() {
        return CALLS;
    }

    @Override
    public Instant answerBefore(Instant calledAt) {
        return calledAt.plus(TO_ANSWER);
    }
}
