package com.joutio.identity.problem;

import com.joutio.identity.entity.Suspension;
import com.joutio.shared.problem.Problem;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Les refus d'un compte et de ses droits. */
public abstract sealed class AccountProblem extends Problem {

    private AccountProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    private AccountProblem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, type, detail, context);
    }

    public static final class AccountNotFound extends AccountProblem {

        public AccountNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:user:notFound", "This account does not exist");
        }
    }

    /** Le jeton désigne un compte qui n'existe plus. */
    public static final class AccountUnknown extends AccountProblem {

        public AccountUnknown() {
            super(HttpStatus.UNAUTHORIZED, "urn:joutio:authentification:unknownUser", "This account no longer exists");
        }
    }

    /** Un compte suspendu ne fait plus rien, même avec un jeton encore valable. */
    public static final class AccountBarred extends AccountProblem {

        public AccountBarred(Suspension suspension) {
            super(HttpStatus.FORBIDDEN, "urn:joutio:authorization:accountSuspended", "This account is suspended");
            getBody().setProperty("suspendedUntil", suspension.getUntil());
            getBody().setProperty("suspensionReason", suspension.getReason());
        }
    }

    public static final class AccountAlreadyDeleted extends AccountProblem {

        public AccountAlreadyDeleted() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:identity:userDeleted", "The account is deleted");
        }
    }

    public static final class AccountAlreadySuspended extends AccountProblem {

        public AccountAlreadySuspended() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:identity:accountAlreadySuspended", "The account is already suspended");
        }
    }

    public static final class StaffAccountProtected extends AccountProblem {

        public StaffAccountProtected() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:identity:staffAccountProtected", "A staff account cannot be deleted this way");
        }
    }

    public static final class SystemAccountProtected extends AccountProblem {

        public SystemAccountProtected() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:identity:systemAccountProtected", "The system account cannot be changed this way");
        }
    }

    public static final class OwnAccountProtected extends AccountProblem {

        public OwnAccountProtected() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:identity:ownAccountProtected", "This decision cannot be taken on one's own account");
        }
    }

    public static final class PremiumAlreadyActive extends AccountProblem {

        public PremiumAlreadyActive() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:identity:premiumAlreadyActive", "A premium right is already active: revoke it before granting another one");
        }
    }

    public static final class PremiumRequired extends AccountProblem {

        public PremiumRequired(String detail) {
            super(HttpStatus.FORBIDDEN, "urn:joutio:authorization:premiumRequired", detail);
        }
    }

    public static final class InvalidBirthDate extends AccountProblem {

        public InvalidBirthDate() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:identity:invalidBirthDate", "This birth date is not valid");
        }
    }

    public static final class Underage extends AccountProblem {

        public Underage(int minAge) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:identity:underage", "Joutio is restricted to players aged " + minAge + " and over",
                    Map.of("minAge", minAge));
        }
    }

    public static final class InvalidEmail extends AccountProblem {

        public InvalidEmail() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:user:invalidEmailFormat", "This e-mail address is not valid");
        }
    }

    public static final class InvalidTermsVersion extends AccountProblem {

        public InvalidTermsVersion() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:identity:invalidTermsVersion", "The terms version is empty or too long");
        }
    }

    public static final class ModerationNoteEmpty extends AccountProblem {

        public ModerationNoteEmpty() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:moderation:noteEmpty", "The note is empty");
        }
    }

    public static final class ModerationNoteTooLong extends AccountProblem {

        public ModerationNoteTooLong() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:moderation:noteTooLong", "The note must not exceed 500 characters");
        }
    }

    public static final class InvalidModerationTerm extends AccountProblem {

        public InvalidModerationTerm(long maxDays) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:moderation:termInvalid", "A term must last between one hour and " + maxDays + " days",
                    Map.of("maxDays", maxDays));
        }
    }
}
