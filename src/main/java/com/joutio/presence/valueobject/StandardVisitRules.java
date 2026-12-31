package com.joutio.presence.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

class StandardVisitRules implements VisitRules {

    private static final Duration ABSENCE = Duration.ofMinutes(15);

    @Override
    public boolean announced(@Nullable Instant lastSeenAt, Instant now) {
        return lastSeenAt == null || !lastSeenAt.isAfter(now.minus(ABSENCE));
    }
}
