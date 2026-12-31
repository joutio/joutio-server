package com.joutio.media.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Quand une image envoyée puis abandonnée peut être purgée. */
public record MediaAssetRules(Duration uploading, Duration unusedKept) implements ValueObject {

    public static final MediaAssetRules STANDARD = new MediaAssetRules(Duration.ofHours(1), Duration.ofDays(7));

    /** Plus récent, l'envoi est peut-être encore en cours. */
    public Instant uploadedBefore(Instant now) {
        return now.minus(uploading);
    }

    public Instant unusedSince(Instant now) {
        return now.minus(unusedKept);
    }
}
