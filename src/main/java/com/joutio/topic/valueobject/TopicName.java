package com.joutio.topic.valueobject;

import com.joutio.topic.problem.TopicProblem.TopicNameEmpty;
import com.joutio.topic.problem.TopicProblem.TopicNameTooLong;
import org.jmolecules.ddd.types.ValueObject;

public record TopicName(String name) implements ValueObject {

    public TopicName {
        name = name.trim();
        if (name.isEmpty()) {
            throw new TopicNameEmpty();
        }
        if (name.length() > 255) {
            throw new TopicNameTooLong();
        }
    }
}
