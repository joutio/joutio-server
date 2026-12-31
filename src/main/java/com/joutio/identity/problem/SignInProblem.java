package com.joutio.identity.problem;

import com.joutio.identity.entity.Suspension;
import com.joutio.shared.problem.Problem;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Les refus d'une connexion, par code, Google ou Facebook. */
public abstract sealed class SignInProblem extends Problem {

    private SignInProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    private SignInProblem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, type, detail, context);
    }

    public static final class SignInNotFound extends SignInProblem {

        public SignInNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:identity:signInNotFound", "This sign-in has expired or does not exist");
        }
    }

    public static final class SignInSuspended extends SignInProblem {

        public SignInSuspended(Suspension suspension) {
            super(HttpStatus.FORBIDDEN, "urn:joutio:identity:accountSuspended", "This account is suspended");
            getBody().setProperty("suspendedUntil", suspension.getUntil());
            getBody().setProperty("suspensionReason", suspension.getReason());
        }
    }

    public static final class SessionOver extends SignInProblem {

        public SessionOver() {
            super(HttpStatus.UNAUTHORIZED, "urn:joutio:auth:oauth2Error", "This session is over");
        }
    }

    public static final class TermsVersionOutdated extends SignInProblem {

        public TermsVersionOutdated(String inForce) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:identity:termsVersionOutdated", "Newer terms are in force",
                    Map.of("termsVersion", inForce));
        }
    }

    public static final class InvalidGoogleToken extends SignInProblem {

        public InvalidGoogleToken() {
            super(HttpStatus.UNAUTHORIZED, "urn:joutio:auth:invalidGoogleToken", "This Google token is not valid");
        }
    }

    public static final class GoogleUnavailable extends SignInProblem {

        public GoogleUnavailable() {
            super(HttpStatus.SERVICE_UNAVAILABLE, "urn:joutio:auth:googleUnavailable", "Google sign-in is unavailable");
        }
    }

    public static final class InvalidFacebookToken extends SignInProblem {

        public InvalidFacebookToken() {
            super(HttpStatus.UNAUTHORIZED, "urn:joutio:auth:invalidFacebookToken", "This Facebook token is not valid");
        }
    }

    public static final class FacebookUnavailable extends SignInProblem {

        public FacebookUnavailable() {
            super(HttpStatus.SERVICE_UNAVAILABLE, "urn:joutio:auth:facebookUnavailable", "Facebook sign-in is unavailable");
        }
    }

    public static final class FacebookEmailMissing extends SignInProblem {

        public FacebookEmailMissing() {
            super(HttpStatus.UNPROCESSABLE_CONTENT, "urn:joutio:auth:facebookEmailMissing", "Facebook did not provide an email");
        }
    }
}
