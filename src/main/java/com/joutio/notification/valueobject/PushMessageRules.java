package com.joutio.notification.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Les essais d'un envoi mobile, et quand lire son reçu. */
public record PushMessageRules(int attempts, Duration firstRetry, Duration receipt, Duration timeToLive, Duration kept) implements ValueObject {

    public static final PushMessageRules STANDARD = new PushMessageRules(5, Duration.ofSeconds(5), Duration.ofMinutes(15), Duration.ofHours(1),
            Duration.ofDays(7));

    /** L'échéance de la notification, ou celle d'une notification qui n'en a pas. */
    public Instant expiresAt(@Nullable Instant notificationExpiresAt, Instant now) {
        return notificationExpiresAt == null ? now.plus(timeToLive) : notificationExpiresAt;
    }

    public Instant forgottenBefore(Instant now) {
        return now.minus(kept);
    }

    public Instant receiptAt(Instant sentAt) {
        return sentAt.plus(receipt);
    }

    /** Le délai double à chaque essai. */
    public Instant retryAt(int attempts, Instant now) {
        return now.plus(firstRetry.multipliedBy(1L << Math.max(0, attempts - 1)));
    }
}
