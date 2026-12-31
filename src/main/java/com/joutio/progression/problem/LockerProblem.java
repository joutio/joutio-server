package com.joutio.progression.problem;

import com.joutio.shared.problem.Problem;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Les refus de ce que porte un joueur. */
public abstract sealed class LockerProblem extends Problem {

    private LockerProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    private LockerProblem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, type, detail, context);
    }

    public static final class ArticleLocked extends LockerProblem {

        public ArticleLocked() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:authorization:articleLocked", "This article is unlocked by a reward or Premium");
        }
    }

    public static final class TitleNotEarned extends LockerProblem {

        public TitleNotEarned(String reachedGrade) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:titleNotEarned", "The title has not been unlocked",
                    Map.of("reachedGrade", reachedGrade));
        }
    }

    public static final class InvalidAvatarTraits extends LockerProblem {

        public InvalidAvatarTraits(String detail) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:avatarTraitsInvalid", detail);
        }
    }
}
