package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;

/** Une revanche se répond tout de suite, l'adversaire encore devant son résultat. */
class RematchRules extends StandardChallengeRules {

    @Override
    public Instant expiresAt(Instant issuedAt) {
        return issuedAt.plus(Duration.ofSeconds(10));
    }
}
