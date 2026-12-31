package com.joutio.progression.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'une lecture de la progression. */
public abstract sealed class PlayerProgressProblem extends Problem {

    private PlayerProgressProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class InvalidActivityRange extends PlayerProgressProblem {

        public InvalidActivityRange() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:invalidActivityRange", "The activity range is invalid");
        }
    }
}
