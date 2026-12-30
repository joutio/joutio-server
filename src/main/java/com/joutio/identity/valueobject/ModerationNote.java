package com.joutio.identity.valueobject;

import com.joutio.shared.exception.Problem;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** Le mot interne de l'administration sur une décision : 1 à 500 caractères. */
public record ModerationNote(String note) implements ValueObject {

    public ModerationNote {
        note = note.trim();
        if (note.isEmpty()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:moderation:noteEmpty", "The note is empty");
        }
        if (note.length() > 500) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:moderation:noteTooLong", "The note must not exceed 500 characters");
        }
    }
}
