package com.joutio.moderation.valueobject;

import com.joutio.moderation.problem.ReportedQuestionProblem.InvalidQuestionReport;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** La précision libre d'un signalement de question, de 500 caractères au plus. */
public record ReportComment(String text) implements ValueObject {

    public static final int MAX_LENGTH = 500;

    public ReportComment {
        text = text.strip();
        if (text.length() > MAX_LENGTH) {
            throw new InvalidQuestionReport("A report comment must not exceed " + MAX_LENGTH + " characters");
        }
    }

    /** Une précision vide n'en est pas une. */
    public static @Nullable ReportComment of(@Nullable String text) {
        return text == null || text.isBlank() ? null : new ReportComment(text);
    }
}
