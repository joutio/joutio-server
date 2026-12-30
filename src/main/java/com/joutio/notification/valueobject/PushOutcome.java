package com.joutio.notification.valueobject;

import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** La réponse d'Expo à un envoi ou à une demande de reçu. */
public record PushOutcome(Result result, @Nullable String ticket) implements ValueObject {

    public enum Result {ACCEPTED, DELIVERED, RETRY, INVALID_TOKEN, REJECTED}

    public static PushOutcome accepted(String ticket) {
        return new PushOutcome(Result.ACCEPTED, ticket);
    }

    public static PushOutcome of(Result result) {
        return new PushOutcome(result, null);
    }
}
