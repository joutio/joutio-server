package com.joutio.matchmaking.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'une recherche d'adversaire. */
public abstract sealed class MatchmakingProblem extends Problem {

    private MatchmakingProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class MatchmakingNotFound extends MatchmakingProblem {

        public MatchmakingNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:matchmaking:notFound", "Cette recherche n'existe pas");
        }
    }

    public static final class PlayerNotInMatchmaking extends MatchmakingProblem {

        public PlayerNotInMatchmaking() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:matchmaking:playerNotInMatchmaking", "Cette recherche est celle d'un autre joueur");
        }
    }

    public static final class OwnMatchmaking extends MatchmakingProblem {

        public OwnMatchmaking() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:matchmaking:own", "Un joueur ne peut pas choisir sa propre recherche");
        }
    }

    public static final class OpponentAlreadyFound extends MatchmakingProblem {

        public OpponentAlreadyFound() {
            super(HttpStatus.CONFLICT, "urn:joutio:matchmaking:opponentAlreadyFound", "Ce joueur a déjà trouvé un adversaire");
        }
    }

    public static final class MatchmakingEnded extends MatchmakingProblem {

        public MatchmakingEnded() {
            super(HttpStatus.CONFLICT, "urn:joutio:matchmaking:ended", "Ce joueur ne cherche plus d'adversaire");
        }
    }
}
