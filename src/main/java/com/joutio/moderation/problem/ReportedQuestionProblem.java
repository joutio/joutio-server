package com.joutio.moderation.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus du signalement d'une question. */
public abstract sealed class ReportedQuestionProblem extends Problem {

    private ReportedQuestionProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class QuestionReportNotFound extends ReportedQuestionProblem {

        public QuestionReportNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:question:reportNotFound", "This report does not exist");
        }
    }

    public static final class QuestionReportNotAllowed extends ReportedQuestionProblem {

        public QuestionReportNotAllowed() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:question:reportNotAllowed", "Only a question played in a finished game can be reported");
        }
    }

    public static final class InvalidQuestionReport extends ReportedQuestionProblem {

        public InvalidQuestionReport(String detail) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:question:reportInvalid", detail);
        }
    }
}
