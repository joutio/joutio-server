package com.joutio.matchmaking.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'une partie rapide. */
public abstract sealed class QuickMatchProblem extends Problem {

    private QuickMatchProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class QuickMatchNotFound extends QuickMatchProblem {

        public QuickMatchNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:quickMatch:notFound", "Cette partie rapide n'existe pas");
        }
    }

    public static final class OwnQuickMatch extends QuickMatchProblem {

        public OwnQuickMatch() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:quickMatch:own", "Un joueur ne peut pas rejoindre sa propre partie rapide");
        }
    }

    public static final class QuickMatchAlreadyJoined extends QuickMatchProblem {

        public QuickMatchAlreadyJoined() {
            super(HttpStatus.CONFLICT, "urn:joutio:quickMatch:alreadyJoined", "Ce joueur a déjà trouvé un adversaire");
        }
    }

    public static final class QuickMatchUnavailable extends QuickMatchProblem {

        public QuickMatchUnavailable() {
            super(HttpStatus.CONFLICT, "urn:joutio:quickMatch:unavailable", "Ce joueur n'attend plus d'adversaire");
        }
    }
}
