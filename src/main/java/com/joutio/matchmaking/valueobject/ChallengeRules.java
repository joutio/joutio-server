package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Le temps laissé pour répondre à un défi, entre deux relances, et combien en envoyer. Une revanche se répond tout de suite. */
public record ChallengeRules(Duration toAnswer, Duration betweenReminders, Quota pending) implements ValueObject {

    public static ChallengeRules of(boolean rematch) {
        return new ChallengeRules(rematch ? Duration.ofSeconds(10) : Duration.ofDays(1), Duration.ofMinutes(10), new Quota(5, 20));
    }

    public Instant expiresAt(Instant issuedAt) {
        return issuedAt.plus(toAnswer);
    }

    public Instant remindableAt(Instant remindedAt) {
        return remindedAt.plus(betweenReminders);
    }
}
