package com.joutio.screen.view;

import com.joutio.moderation.entity.QuestionReport;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.valueobject.Choice;
import org.jspecify.annotations.Nullable;

/** La question telle qu'elle a été signalée, quand elle a changé depuis. */
public record ReportedContentItem(WorkshopQuestionView question, Choice correctAnswer) {

    /** Rien quand la question est restée telle que signalée. */
    public static @Nullable ReportedContentItem of(Question question, QuestionReport report) {
        if (!report.played().differsFrom(question.getWordings(), question.getCorrect(), question.getImageUrl())) {
            return null;
        }
        return new ReportedContentItem(
                new WorkshopQuestionView(question.getId(), report.getPlayedText(), report.getPlayedAnswers(), report.getPlayedImageUrl(), null),
                report.getPlayedCorrectAnswer());
    }
}
