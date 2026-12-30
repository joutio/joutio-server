package com.joutio.screen.view;

import com.joutio.game.entity.Round;
import com.joutio.topic.valueobject.Choice;
import com.joutio.game.valueobject.RoundStatus;
import com.joutio.game.valueobject.Seat;
import com.joutio.shared.valueobject.Language;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Une manche vue par le lecteur : la question n'apparaît qu'à son affichage, la bonne réponse qu'à la clôture. */
public record DuelRound(int round, boolean bonus, RoundStatus status, @Nullable Instant introAt, @Nullable Instant shownAt, @Nullable Instant revealAt,
                        @Nullable Instant revealedAt, @Nullable Instant answerDeadlineAt, @Nullable Instant closedAt,
                        @Nullable QuestionView question, @Nullable Choice correctAnswer,
                        @Nullable AnswerView myAnswer, @Nullable AnswerView opponentAnswer) {

    static DuelRound of(Round round, Seat me, Language language) {
        return new DuelRound(round.getNumber(), round.bonus(), round.getStatus(), round.getIntroAt(), round.getShownAt(), round.getRevealAt(),
                round.getRevealedAt(), round.getAnswerDeadlineAt(), round.getClosedAt(),
                !round.shown() ? null : QuestionView.of(round, language),
                round.getStatus() == RoundStatus.CLOSED ? round.getCorrect() : null,
                AnswerView.of(round, me, true), AnswerView.of(round, me.other(), false));
    }
}
