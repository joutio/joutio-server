package com.joutio.topic.valueobject;

import com.joutio.shared.valueobject.Language;
import com.joutio.topic.problem.TopicProblem.TopicNameEmpty;
import com.joutio.topic.problem.TopicProblem.TopicNameTooLong;
import java.util.Map;
import java.util.stream.Stream;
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

    /** Le nom dans la langue, sinon en français, sinon dans l'autre ; un brouillon sans nom en reçoit un par défaut. */
    public static String in(Map<Language, TopicName> names, Language language) {
        return Stream.of(language, Language.FR, Language.EN)
                .filter(names::containsKey)
                .map(it -> names.get(it).name())
                .findFirst()
                .orElse(language == Language.FR ? "Sujet sans nom" : "Untitled topic");
    }
}
