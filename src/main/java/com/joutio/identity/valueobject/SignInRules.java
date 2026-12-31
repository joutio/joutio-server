package com.joutio.identity.valueobject;

import java.time.Instant;

/** Le temps laissé pour finir une connexion. */
public interface SignInRules {

    SignInRules STANDARD = new StandardSignInRules();

    Instant expiresAt(Instant startedAt);
}
