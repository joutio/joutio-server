package com.joutio.moderation.valueobject;

import com.joutio.shared.exception.Problem;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** Ce qui ne va pas, avec les mots de celui qui le signale : 10 à 2 000 caractères. */
public record BugDescription(String description) implements ValueObject {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 2000;

    public BugDescription {
        description = description.strip();
        if (description.length() < MIN_LENGTH || description.length() > MAX_LENGTH) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:bug:invalid",
                    "A bug is described in " + MIN_LENGTH + " to " + MAX_LENGTH + " characters");
        }
    }
}
