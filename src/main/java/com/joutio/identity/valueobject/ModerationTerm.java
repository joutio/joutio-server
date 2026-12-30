package com.joutio.identity.valueobject;

import com.joutio.shared.exception.Problem;
import java.time.Duration;
import java.util.Map;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** La durée d'une suspension ou d'un droit Premium : d'une heure à 3 650 jours. Sans limite, il n'y a pas de durée. */
public record ModerationTerm(Duration duration) implements ValueObject {

    private static final long MAX_DAYS = 3650;

    public ModerationTerm {
        if (duration.compareTo(Duration.ofHours(1)) < 0 || duration.compareTo(Duration.ofDays(MAX_DAYS)) > 0) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:moderation:termInvalid",
                    "A term must last between one hour and " + MAX_DAYS + " days", Map.of("maxDays", MAX_DAYS));
        }
    }
}
