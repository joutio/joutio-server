package com.joutio.moderation.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardReportedQuestionRules implements ReportedQuestionRules {

    private static final int REPORTERS = 3;
    private static final Duration WINDOW = Duration.ofDays(7);

    @Override
    public boolean suspends(long reporters) {
        return reporters >= REPORTERS;
    }

    @Override
    public Instant countedFrom(Instant questionCountedFrom, Instant now) {
        Instant start = now.minus(WINDOW);
        return start.isAfter(questionCountedFrom) ? start : questionCountedFrom;
    }
}
