package com.joutio.identity.valueobject;

import com.joutio.identity.problem.AccountProblem.ModerationNoteEmpty;
import com.joutio.identity.problem.AccountProblem.ModerationNoteTooLong;
import org.jmolecules.ddd.types.ValueObject;

/** Le mot interne de l'administration sur une décision : 1 à 500 caractères. */
public record ModerationNote(String note) implements ValueObject {

    public ModerationNote {
        note = note.trim();
        if (note.isEmpty()) {
            throw new ModerationNoteEmpty();
        }
        if (note.length() > 500) {
            throw new ModerationNoteTooLong();
        }
    }
}
