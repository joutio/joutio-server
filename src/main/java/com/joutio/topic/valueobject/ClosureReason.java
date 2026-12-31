package com.joutio.topic.valueobject;

import com.joutio.topic.problem.TopicProblem.InvalidClosureReason;
import org.jmolecules.ddd.types.ValueObject;

/** Le motif d'une fermeture par le staff, communiqué au créateur. */
public record ClosureReason(String closedReason) implements ValueObject {

    public ClosureReason {
        closedReason = closedReason.trim();
        if (closedReason.isEmpty() || closedReason.length() > 500) {
            throw new InvalidClosureReason();
        }
    }
}
