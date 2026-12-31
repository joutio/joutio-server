package com.joutio.moderation.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardReportThrottleRules implements ReportThrottleRules {

    private static final int SENDINGS = 5;
    private static final Duration WINDOW = Duration.ofHours(1);

    @Override
    public boolean admits(int alreadySent) {
        return alreadySent < SENDINGS;
    }

    @Override
    public Instant countedFrom(Instant now) {
        return now.minus(WINDOW);
    }
}
