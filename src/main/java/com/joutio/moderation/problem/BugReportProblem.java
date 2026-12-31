package com.joutio.moderation.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'un signalement de bug. */
public abstract sealed class BugReportProblem extends Problem {

    private BugReportProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class BugReportNotFound extends BugReportProblem {

        public BugReportNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:bug:notFound", "The bug report was not found");
        }
    }

    public static final class InvalidBugDescription extends BugReportProblem {

        public InvalidBugDescription(int minLength, int maxLength) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:bug:invalid", "A bug is described in " + minLength + " to " + maxLength + " characters");
        }
    }

    public static final class TooManyBugReports extends BugReportProblem {

        public TooManyBugReports() {
            super(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:bug:tooMany", "Too many bugs reported within the hour. Try again later");
        }
    }
}
