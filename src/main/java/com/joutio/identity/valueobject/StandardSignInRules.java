package com.joutio.identity.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardSignInRules implements SignInRules {

    private static final Duration VALIDITY = Duration.ofMinutes(15);

    @Override
    public Instant expiresAt(Instant startedAt) {
        return startedAt.plus(VALIDITY);
    }
}
