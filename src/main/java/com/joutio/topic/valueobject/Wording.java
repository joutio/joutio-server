package com.joutio.topic.valueobject;

import com.joutio.topic.problem.QuestionProblem.ImageDescriptionEmpty;
import com.joutio.topic.problem.QuestionProblem.ImageDescriptionTooLong;
import com.joutio.topic.problem.QuestionProblem.InvalidAnswers;
import com.joutio.topic.problem.QuestionProblem.QuestionTextEmpty;
import com.joutio.topic.problem.QuestionProblem.QuestionTextTooLong;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Une question et ses quatre réponses dans une langue. */
public record Wording(String text, String a, String b, String c, String d, @Nullable String imageAlt) implements ValueObject {

    public Wording {
        text = text.trim();
        if (text.isEmpty()) {
            throw new QuestionTextEmpty();
        }
        if (text.length() > 255) {
            throw new QuestionTextTooLong();
        }
        a = answer(a);
        b = answer(b);
        c = answer(c);
        d = answer(d);
        if (imageAlt != null && imageAlt.isBlank()) {
            throw new ImageDescriptionEmpty();
        }
        if (imageAlt != null && imageAlt.length() > 125) {
            throw new ImageDescriptionTooLong();
        }
    }

    private static String answer(String answer) {
        if (answer.isBlank()) {
            throw new InvalidAnswers();
        }
        return answer.trim();
    }
}
