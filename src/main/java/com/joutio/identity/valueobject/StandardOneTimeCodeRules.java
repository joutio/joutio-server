package com.joutio.identity.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardOneTimeCodeRules implements OneTimeCodeRules {

    private static final Duration VALIDITY = Duration.ofMinutes(10);
    private static final Duration BEFORE_ANOTHER = Duration.ofSeconds(60);
    private static final int ATTEMPTS = 5;
    private static final int SIGN_IN_CODES_A_DAY = 10;

    @Override
    public boolean usable(Instant sentAt, int attempts, Instant now) {
        return attempts < ATTEMPTS && now.isBefore(sentAt.plus(VALIDITY));
    }

    @Override
    public boolean tooSoonForAnother(Instant sentAt, Instant now) {
        return now.isBefore(sentAt.plus(BEFORE_ANOTHER));
    }

    @Override
    public boolean dailyLimitReached(CodePurpose purpose, int sentThatDay) {
        return purpose == CodePurpose.SIGN_IN && sentThatDay >= SIGN_IN_CODES_A_DAY;
    }
}
