package com.joutio.notification.valueobject;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Les essais d'un envoi mobile, et quand lire son reçu. */
public interface PushMessageRules {

    PushMessageRules STANDARD = new StandardPushMessageRules();

    int attempts();

    /** L'échéance de la notification, ou celle d'une notification qui n'en a pas. */
    Instant expiresAt(@Nullable Instant notificationExpiresAt, Instant now);

    Instant receiptAt(Instant sentAt);

    /** Le délai double à chaque essai. */
    Instant retryAt(int attempts, Instant now);

    Instant forgottenBefore(Instant now);
}
