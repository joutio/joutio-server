package com.joutio.screen.view;

import com.joutio.game.entity.Round;
import com.joutio.game.valueobject.Seat;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.Choice;
import org.jspecify.annotations.Nullable;

/** Une manche close dans la revue du résultat, vue par le lecteur. */
public record ReviewRound(int round, boolean bonus, QuestionView question, Choice correctAnswer,
                          @Nullable AnswerView myAnswer, @Nullable AnswerView opponentAnswer) {

    static ReviewRound of(Round round, Seat me, Language language) {
        return new ReviewRound(round.getNumber(), round.bonus(), QuestionView.of(round, language), round.getCorrect(),
                AnswerView.of(round, me, true), AnswerView.of(round, me.other(), false));
    }
}
