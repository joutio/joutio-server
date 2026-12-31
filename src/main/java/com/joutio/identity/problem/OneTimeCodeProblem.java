package com.joutio.identity.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'un code reçu par e-mail. */
public abstract sealed class OneTimeCodeProblem extends Problem {

    private OneTimeCodeProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class InvalidLoginCode extends OneTimeCodeProblem {

        public InvalidLoginCode() {
            super(HttpStatus.UNAUTHORIZED, "urn:joutio:auth:invalidLoginCode", "This code is wrong, expired or already used");
        }
    }

    public static final class InvalidDeletionCode extends OneTimeCodeProblem {

        public InvalidDeletionCode() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:account:invalidDeletionCode", "This code is wrong, expired or already used");
        }
    }
}
