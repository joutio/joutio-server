package com.joutio.moderation.valueobject;

import com.joutio.shared.exception.Problem;
import java.util.Set;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;

/** Les motifs du signalement d'une question, au moins un. */
public record QuestionReportReasons(Set<QuestionReportReason> values) implements ValueObject {

    public QuestionReportReasons {
        if (values == null || values.isEmpty()) {
            throw invalid("At least one report reason is required");
        }
        values = Set.copyOf(values);
    }

    static Problem invalid(String detail) {
        return new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:question:reportInvalid", detail);
    }
}
