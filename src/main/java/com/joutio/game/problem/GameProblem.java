package com.joutio.game.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'une partie, de ses manches et de son résultat. */
public abstract sealed class GameProblem extends Problem {

    private GameProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class GameNotFound extends GameProblem {

        public GameNotFound() {
            super(HttpStatus.NOT_FOUND, "urn:joutio:game:notFound", "Cette partie n'existe pas");
        }
    }

    public static final class NotEnoughQuestions extends GameProblem {

        public NotEnoughQuestions(int actual, int required) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:game:notEnoughQuestions", actual + " questions au lieu de " + required);
        }
    }

    public static final class ParticipantNotInGame extends GameProblem {

        public ParticipantNotInGame() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:game:participantNotInGame", "Ce joueur ne joue pas cette partie");
        }
    }

    public static final class GameNotInProgress extends GameProblem {

        public GameNotInProgress() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:game:notInProgress", "La partie est terminée");
        }
    }

    public static final class RoundMismatch extends GameProblem {

        public RoundMismatch(int currentRound) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:game:roundMismatch", "La manche en cours est la " + currentRound);
        }
    }

    public static final class RoundNotRevealed extends GameProblem {

        public RoundNotRevealed(int round) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:game:roundNotRevealed", "La manche " + round + " n'accepte pas encore de réponse");
        }
    }

    public static final class AnswerAfterDeadline extends GameProblem {

        public AnswerAfterDeadline(int round) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:game:answerAfterDeadline", "La réponse à la manche " + round + " est arrivée trop tard");
        }
    }
}
