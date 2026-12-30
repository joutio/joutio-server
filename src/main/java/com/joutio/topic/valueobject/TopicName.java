package com.joutio.topic.valueobject;

import com.joutio.shared.exception.Problem;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

public record TopicName(String name) implements ValueObject {

    public TopicName {
        name = name.trim();
        if (name.isEmpty()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:nameEmpty", "The name is empty");
        }
        if (name.length() > 255) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:topic:nameTooLong", "The name must not exceed 255 characters");
        }
    }
}
