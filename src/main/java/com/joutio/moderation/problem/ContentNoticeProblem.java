package com.joutio.moderation.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'une notification de contenu illicite. */
public abstract sealed class ContentNoticeProblem extends Problem {

    private ContentNoticeProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class ContentNoticeNotFound extends ContentNoticeProblem {

        public ContentNoticeNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:notice:notFound", "The content notice was not found");
        }
    }

    public static final class ContentNoticeIncomplete extends ContentNoticeProblem {

        public ContentNoticeIncomplete() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:notice:invalid", "A required field of the notice is missing");
        }
    }

    public static final class GoodFaithRequired extends ContentNoticeProblem {

        public GoodFaithRequired() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:notice:goodFaithRequired", "Confirm that the information in the notice is accurate (goodFaith=true)");
        }
    }

    public static final class TooManyContentNotices extends ContentNoticeProblem {

        public TooManyContentNotices() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:notice:tooMany", "Too many notices from this address. Try again later or write to contacts@joutio.com");
        }
    }
}
