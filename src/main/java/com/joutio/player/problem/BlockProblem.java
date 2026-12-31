package com.joutio.player.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'un blocage. */
public abstract sealed class BlockProblem extends Problem {

    private BlockProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class BlockSelf extends BlockProblem {

        public BlockSelf() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:player:blockSelf", "Un joueur ne peut pas se bloquer");
        }
    }
}
