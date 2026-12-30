package com.joutio.player.valueobject;

import com.joutio.shared.exception.Problem;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** La présentation du joueur : 1 à 300 caractères. */
public record Bio(String bio) implements ValueObject {

    public Bio {
        bio = bio.trim();
        if (bio.isEmpty()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:profile:bioEmpty", "An empty bio is removed, not kept");
        }
        if (bio.length() > 300) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:profile:bioTooLong", "The bio must not exceed 300 characters");
        }
    }
}
