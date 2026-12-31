package com.joutio.topic.valueobject;

import com.joutio.shared.valueobject.Language;
import com.joutio.topic.problem.TopicProblem.InvalidTopicTitle;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.jmolecules.ddd.types.ValueObject;

/** Le titre qu'un joueur gagne en atteignant un palier du sujet, dans une langue. */
public record TopicTitle(@Enumerated(EnumType.STRING) Language language, @Enumerated(EnumType.STRING) TitleTier tier, String title) implements ValueObject {

    public TopicTitle {
        title = title.trim();
        if (title.isEmpty() || title.length() > 40) {
            throw new InvalidTopicTitle();
        }
    }
}
