package com.joutio.collection.problem;

import com.joutio.shared.problem.Problem;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Les refus de ce que porte un joueur. */
public abstract sealed class LoadoutProblem extends Problem {

    private LoadoutProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    private LoadoutProblem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, type, detail, context);
    }

    public static final class CosmeticLocked extends LoadoutProblem {

        public CosmeticLocked() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:authorization:articleLocked", "This cosmetic is unlocked by a reward or Premium");
        }
    }

    public static final class TitleNotEarned extends LoadoutProblem {

        public TitleNotEarned(String reachedGrade) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:titleNotEarned", "The title has not been unlocked",
                    Map.of("reachedGrade", reachedGrade));
        }
    }

    public static final class InvalidAvatarTraits extends LoadoutProblem {

        public InvalidAvatarTraits(String detail) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:profile:avatarTraitsInvalid", detail);
        }
    }
}
