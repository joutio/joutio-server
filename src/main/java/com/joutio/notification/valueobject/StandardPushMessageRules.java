package com.joutio.notification.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

class StandardPushMessageRules implements PushMessageRules {

    private static final int ATTEMPTS = 5;
    private static final Duration FIRST_RETRY = Duration.ofSeconds(5);
    private static final Duration RECEIPT = Duration.ofMinutes(15);
    private static final Duration TIME_TO_LIVE = Duration.ofHours(1);
    private static final Duration KEPT = Duration.ofDays(7);

    @Override
    public int attempts() {
        return ATTEMPTS;
    }

    @Override
    public Instant expiresAt(@Nullable Instant notificationExpiresAt, Instant now) {
        return notificationExpiresAt == null ? now.plus(TIME_TO_LIVE) : notificationExpiresAt;
    }

    @Override
    public Instant receiptAt(Instant sentAt) {
        return sentAt.plus(RECEIPT);
    }

    @Override
    public Instant retryAt(int attempts, Instant now) {
        return now.plus(FIRST_RETRY.multipliedBy(1L << Math.max(0, attempts - 1)));
    }

    @Override
    public Instant forgottenBefore(Instant now) {
        return now.minus(KEPT);
    }
}
