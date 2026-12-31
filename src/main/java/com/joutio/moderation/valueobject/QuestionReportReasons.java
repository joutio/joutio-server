package com.joutio.moderation.valueobject;

import com.joutio.moderation.problem.ReportedQuestionProblem.InvalidQuestionReport;
import java.util.Set;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Les motifs du signalement d'une question, au moins un. */
public record QuestionReportReasons(Set<QuestionReportReason> values) implements ValueObject {

    public QuestionReportReasons {
        if (values == null || values.isEmpty()) {
            throw new InvalidQuestionReport("At least one report reason is required");
        }
        values = Set.copyOf(values);
    }
}
