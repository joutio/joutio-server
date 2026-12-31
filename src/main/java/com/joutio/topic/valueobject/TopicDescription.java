package com.joutio.topic.valueobject;

import com.joutio.topic.problem.TopicProblem.TopicDescriptionEmpty;
import com.joutio.topic.problem.TopicProblem.TopicDescriptionTooLong;
import org.jmolecules.ddd.types.ValueObject;

public record TopicDescription(String description) implements ValueObject {

    public TopicDescription {
        description = description.trim();
        if (description.isEmpty()) {
            throw new TopicDescriptionEmpty();
        }
        if (description.length() > 500) {
            throw new TopicDescriptionTooLong();
        }
    }
}
