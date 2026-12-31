package com.joutio.moderation.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus du signalement d'un joueur. */
public abstract sealed class ReportedPlayerProblem extends Problem {

    private ReportedPlayerProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class PlayerReportNotFound extends ReportedPlayerProblem {

        public PlayerReportNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:user:reportNotFound", "This report does not exist");
        }
    }

    public static final class PlayerReportNotAllowed extends ReportedPlayerProblem {

        public PlayerReportNotAllowed(String detail) {
            super(HttpStatus.FORBIDDEN, "urn:joutio:user:reportNotAllowed", detail);
        }
    }

    public static final class ReportedPlayerProtected extends ReportedPlayerProblem {

        public ReportedPlayerProtected() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:user:protectedAccount", "The system account cannot be moderated");
        }
    }

    public static final class ReportedPlayerDeleted extends ReportedPlayerProblem {

        public ReportedPlayerDeleted() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:userReport:targetDeleted", "The user has deleted their account");
        }
    }
}
