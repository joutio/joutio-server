package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Un défi, un salon ou une recherche terminés restent lisibles un moment, le temps que chaque écran l'apprenne. */
public record EndedRules(Duration kept) implements ValueObject {

    public static final EndedRules STANDARD = new EndedRules(Duration.ofMinutes(2));

    public Instant forgottenBefore(Instant now) {
        return now.minus(kept);
    }
}
