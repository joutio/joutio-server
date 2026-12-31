package com.joutio.media.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardMediaAssetRules implements MediaAssetRules {

    private static final Duration UPLOADING = Duration.ofHours(1);
    private static final Duration UNUSED_KEPT = Duration.ofDays(7);

    @Override
    public Instant uploadedBefore(Instant now) {
        return now.minus(UPLOADING);
    }

    @Override
    public Instant unusedSince(Instant now) {
        return now.minus(UNUSED_KEPT);
    }
}
