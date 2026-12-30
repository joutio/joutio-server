package com.joutio.topic.valueobject;

import com.joutio.shared.exception.Problem;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

public record TopicDescription(String description) implements ValueObject {

    public TopicDescription {
        description = description.trim();
        if (description.isEmpty()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:descriptionEmpty", "The description is empty");
        }
        if (description.length() > 500) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:descriptionTooLong", "The description must not exceed 500 characters");
        }
    }
}
