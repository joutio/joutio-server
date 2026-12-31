package com.joutio.topic.problem;

import com.joutio.shared.problem.Problem;
import com.joutio.topic.valueobject.TopicPlan;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Les refus d'un sujet et de son équipe. */
public abstract sealed class TopicProblem extends Problem {

    private TopicProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    private TopicProblem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, type, detail, context);
    }

    public static final class TopicNotFound extends TopicProblem {

        public TopicNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:topic:notFound", "This topic does not exist");
        }
    }

    public static final class TopicUnavailable extends TopicProblem {

        public TopicUnavailable() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:unavailable", "This topic cannot be played");
        }
    }

    public static final class NotTopicOwner extends TopicProblem {

        public NotTopicOwner() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:topic:notOwner", "The player's role in the topic team does not allow this action");
        }
    }

    public static final class TopicMemberNotFound extends TopicProblem {

        public TopicMemberNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:topic:memberNotFound", "Not a member");
        }
    }

    public static final class TopicNotInDraft extends TopicProblem {

        public TopicNotInDraft() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:notInDraft", "The topic must be a draft");
        }
    }

    public static final class TopicClosedByModeration extends TopicProblem {

        public TopicClosedByModeration() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:closed", "This topic was closed by moderation and cannot be published");
        }
    }

    public static final class TopicNameRequired extends TopicProblem {

        public TopicNameRequired() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:nameRequired", "A topic needs a French or English name to be published");
        }
    }

    public static final class TopicCategoryRequired extends TopicProblem {

        public TopicCategoryRequired() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:categoryRequired", "A topic needs a category to be published");
        }
    }

    public static final class TooFewApprovedQuestions extends TopicProblem {

        public TooFewApprovedQuestions(int required, long actual) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:question:notEnough", "A topic needs " + required + " approved questions to be published",
                    Map.of("required", required, "actual", actual));
        }
    }

    public static final class DraftQuotaExceeded extends TopicProblem {

        public DraftQuotaExceeded(TopicPlan plan) {
            super(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:topic:draftQuotaExceeded", "The creator has reached the maximum number of drafts",
                    Map.of("limit", plan.getMaxDraftTopics(), "premiumLimit", TopicPlan.PREMIUM.getMaxDraftTopics()));
        }
    }

    public static final class TopicQuotaExceeded extends TopicProblem {

        public TopicQuotaExceeded(TopicPlan plan) {
            super(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:topic:quotaExceeded", "The creator has reached the maximum number of published topics",
                    Map.of("limit", plan.getMaxPublishedTopics(), "premiumLimit", TopicPlan.PREMIUM.getMaxPublishedTopics()));
        }
    }

    public static final class TopicOverQuota extends TopicProblem {

        public TopicOverQuota(long published) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:overQuota", "The creator exceeds the free published topics limit: unpublish topics or renew Premium to edit",
                    Map.of("limit", TopicPlan.FREE.getMaxPublishedTopics(), "premiumLimit", TopicPlan.PREMIUM.getMaxPublishedTopics(), "published", published));
        }
    }

    public static final class QuestionQuotaExceeded extends TopicProblem {

        public QuestionQuotaExceeded(int limit) {
            super(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:question:quotaExceeded", "The topic has reached the maximum number of questions",
                    Map.of("limit", limit, "premiumLimit", TopicPlan.PREMIUM.getMaxQuestionsPerTopic()));
        }
    }

    public static final class TopicNameEmpty extends TopicProblem {

        public TopicNameEmpty() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:nameEmpty", "The name is empty");
        }
    }

    public static final class TopicNameTooLong extends TopicProblem {

        public TopicNameTooLong() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:nameTooLong", "The name must not exceed 255 characters");
        }
    }

    public static final class TopicDescriptionEmpty extends TopicProblem {

        public TopicDescriptionEmpty() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:descriptionEmpty", "The description is empty");
        }
    }

    public static final class TopicDescriptionTooLong extends TopicProblem {

        public TopicDescriptionTooLong() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:descriptionTooLong", "The description must not exceed 500 characters");
        }
    }

    public static final class InvalidTopicTitle extends TopicProblem {

        public InvalidTopicTitle() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:invalidTitles", "A title has 1 to 40 characters");
        }
    }

    public static final class InvalidClosureReason extends TopicProblem {

        public InvalidClosureReason() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:topic:invalidClosureReason", "A closure reason has 1 to 500 characters");
        }
    }
}
