package com.joutio.moderation.valueobject;

import com.joutio.moderation.problem.BugReportProblem.InvalidBugDescription;
import org.jmolecules.ddd.types.ValueObject;

/** Ce qui ne va pas, avec les mots de celui qui le signale : 10 à 2 000 caractères. */
public record BugDescription(String description) implements ValueObject {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 2000;

    public BugDescription {
        description = description.strip();
        if (description.length() < MIN_LENGTH || description.length() > MAX_LENGTH) {
            throw new InvalidBugDescription(MIN_LENGTH, MAX_LENGTH);
        }
    }
}
