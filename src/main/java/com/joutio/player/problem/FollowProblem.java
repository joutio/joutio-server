package com.joutio.player.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'un suivi. */
public abstract sealed class FollowProblem extends Problem {

    private FollowProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class FollowSelf extends FollowProblem {

        public FollowSelf() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:player:followSelf", "A player cannot follow themselves");
        }
    }
}
