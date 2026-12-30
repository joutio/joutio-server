package com.joutio.moderation.valueobject;

import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Ce que l'app joint d'elle-même, pour reproduire le bug. Une information absente est nulle, jamais vide.
 *
 * @param clientVersion la version de {@code @joutio/client} que l'app embarque
 * @param device        le système et l'appareil, ou le navigateur
 */
public record BugContext(@Enumerated(EnumType.STRING) BugPlatform platform, @Nullable String appVersion, @Nullable String clientVersion,
                         String serverVersion, @Nullable String device) implements ValueObject {

    public BugContext {
        appVersion = known(appVersion);
        clientVersion = known(clientVersion);
        device = known(device);
    }

    private static @Nullable String known(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
