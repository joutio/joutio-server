package com.joutio.topic.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'une question. */
public abstract sealed class QuestionProblem extends Problem {

    private QuestionProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class QuestionNotFound extends QuestionProblem {

        public QuestionNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:question:notFound", "This question does not exist");
        }
    }

    public static final class QuestionAlreadyApproved extends QuestionProblem {

        public QuestionAlreadyApproved() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:question:alreadyApproved", "This question is already approved");
        }
    }

    public static final class QuestionAlreadyRejected extends QuestionProblem {

        public QuestionAlreadyRejected() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:question:alreadyRejected", "This question is already rejected");
        }
    }

    public static final class QuestionTextEmpty extends QuestionProblem {

        public QuestionTextEmpty() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:question:textEmpty", "The question text is empty");
        }
    }

    public static final class QuestionTextTooLong extends QuestionProblem {

        public QuestionTextTooLong() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:question:textTooLong", "The question text must not exceed 255 characters");
        }
    }

    public static final class ImageDescriptionEmpty extends QuestionProblem {

        public ImageDescriptionEmpty() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:question:imageAltEmpty", "An empty image description is removed, not kept");
        }
    }

    public static final class ImageDescriptionTooLong extends QuestionProblem {

        public ImageDescriptionTooLong() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:question:imageAltTooLong", "The image description must not exceed 125 characters");
        }
    }

    public static final class InvalidAnswers extends QuestionProblem {

        public InvalidAnswers() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:question:answersInvalid", "The four answers are required");
        }
    }
}
