package com.joutio.topic.valueobject;

import com.joutio.shared.exception.Problem;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** Le motif d'une fermeture par le staff, communiqué au créateur. */
public record ClosureReason(String closedReason) implements ValueObject {

    public ClosureReason {
        closedReason = closedReason.trim();
        if (closedReason.isEmpty() || closedReason.length() > 500) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:invalidClosureReason", "A closure reason has 1 to 500 characters");
        }
    }
}
