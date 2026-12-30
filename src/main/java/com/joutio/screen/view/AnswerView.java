package com.joutio.screen.view;

import com.joutio.game.entity.Round;
import com.joutio.game.valueobject.Answer;
import com.joutio.topic.valueobject.Choice;
import com.joutio.game.valueobject.RoundStatus;
import com.joutio.game.valueobject.Seat;
import org.jspecify.annotations.Nullable;

/** La réponse comptée d'un joueur. Le choix de l'adversaire reste masqué jusqu'à la clôture, son verdict est immédiat. */
public record AnswerView(@Nullable Choice choice, boolean correct, int points, long timeMs) {

    public static @Nullable AnswerView of(Round round, Seat seat, boolean mine) {
        Answer answer = round.getAnswers().get(seat);
        if (answer == null) {
            return null;
        }
        boolean shown = mine || round.getStatus() == RoundStatus.CLOSED;
        return new AnswerView(shown ? answer.choice() : null, round.correct(seat), answer.points(), answer.timeMs());
    }
}
