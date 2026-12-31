package com.joutio.identity.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Le temps laissé pour finir une connexion. */
public record SignInRules(Duration validity) implements ValueObject {

    public static final SignInRules STANDARD = new SignInRules(Duration.ofMinutes(15));

    public Instant expiresAt(Instant startedAt) {
        return startedAt.plus(validity);
    }
}
