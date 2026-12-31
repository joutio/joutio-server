package com.joutio.matchmaking.valueobject;

import java.time.Instant;

/** Le temps laissé pour répondre à un défi, entre deux relances, et combien en envoyer. */
public interface ChallengeRules {

    static ChallengeRules of(boolean rematch) {
        return rematch ? new RematchRules() : new StandardChallengeRules();
    }

    Instant expiresAt(Instant issuedAt);

    Instant remindableAt(Instant remindedAt);

    Quota pending();
}
