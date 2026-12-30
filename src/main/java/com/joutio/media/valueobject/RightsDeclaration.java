package com.joutio.media.valueobject;

import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** L'auteur de l'envoi déclare détenir les droits sur l'image, ou qu'elle en est libre. */
public record RightsDeclaration(Instant rightsDeclaredAt, @Nullable String termsVersion, @Nullable String sourceNote) implements ValueObject {

    public RightsDeclaration {
        termsVersion = cut(termsVersion, 32);
        sourceNote = cut(sourceNote, 255);
    }

    private static @Nullable String cut(@Nullable String text, int length) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String trimmed = text.strip();
        return trimmed.substring(0, Math.min(trimmed.length(), length));
    }
}
