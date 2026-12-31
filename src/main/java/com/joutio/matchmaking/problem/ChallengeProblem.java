package com.joutio.matchmaking.problem;

import com.joutio.shared.problem.Problem;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Les refus d'un défi et d'une revanche. */
public abstract sealed class ChallengeProblem extends Problem {

    private ChallengeProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    private ChallengeProblem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, type, detail, context);
    }

    public static final class ChallengeNotFound extends ChallengeProblem {

        public ChallengeNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:challenge:notFound", "This challenge does not exist");
        }
    }

    public static final class ChallengeSelf extends ChallengeProblem {

        public ChallengeSelf() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:challenge:self", "A player cannot challenge themselves");
        }
    }

    public static final class ChallengeNotPending extends ChallengeProblem {

        public ChallengeNotPending() {
            super(HttpStatus.CONFLICT, "urn:joutio:challenge:notPending", "This challenge is no longer pending");
        }
    }

    public static final class ChallengeNotAllowed extends ChallengeProblem {

        public ChallengeNotAllowed() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:challenge:notAllowed", "This player cannot do this on this challenge");
        }
    }

    public static final class ChallengeAlreadyPending extends ChallengeProblem {

        public ChallengeAlreadyPending() {
            super(HttpStatus.CONFLICT, "urn:joutio:challenge:alreadyPending", "A challenge is already pending with this player on this topic");
        }
    }

    public static final class ChallengeQuotaExceeded extends ChallengeProblem {

        public ChallengeQuotaExceeded(int limit, int premiumLimit) {
            super(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:challenge:quotaExceeded", "The player has reached the maximum number of pending challenges",
                    Map.of("limit", limit, "premiumLimit", premiumLimit));
        }
    }

    public static final class ChallengeReminderCooldown extends ChallengeProblem {

        public ChallengeReminderCooldown(Instant remindableAt) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:challenge:reminderCooldown", "Next reminder possible at " + remindableAt,
                    Map.of("remindableAt", remindableAt));
        }
    }

    public static final class OpponentDeleted extends ChallengeProblem {

        public OpponentDeleted() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:challenge:opponentDeleted", "The opponent has deleted their account");
        }
    }

    public static final class OpponentSuspended extends ChallengeProblem {

        public OpponentSuspended() {
            super(HttpStatus.CONFLICT, "urn:joutio:challenge:opponentSuspended", "The opponent is suspended");
        }
    }

    public static final class RematchNotAllowed extends ChallengeProblem {

        public RematchNotAllowed() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:challenge:rematchNotAllowed", "The player did not play the source game");
        }
    }

    public static final class InvalidRematch extends ChallengeProblem {

        public InvalidRematch() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:challenge:invalidRematch", "The source game did not oppose these two players");
        }
    }
}
