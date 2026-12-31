package com.joutio.media.valueobject;

import java.time.Instant;

/** Quand une image envoyée puis abandonnée peut être purgée. */
public interface MediaAssetRules {

    MediaAssetRules STANDARD = new StandardMediaAssetRules();

    /** Plus récent, l'envoi est peut-être encore en cours. */
    Instant uploadedBefore(Instant now);

    Instant unusedSince(Instant now);
}
