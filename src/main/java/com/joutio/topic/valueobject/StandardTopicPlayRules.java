package com.joutio.topic.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardTopicPlayRules implements TopicPlayRules {

    private static final Duration TRENDING = Duration.ofHours(24);
    private static final Duration KEPT = Duration.ofDays(2);

    @Override
    public Instant trendingFrom(Instant now) {
        return now.minus(TRENDING);
    }

    @Override
    public Instant forgottenBefore(Instant now) {
        return now.minus(KEPT);
    }
}
