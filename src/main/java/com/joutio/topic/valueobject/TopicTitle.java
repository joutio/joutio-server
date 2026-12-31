package com.joutio.topic.valueobject;

import com.joutio.shared.valueobject.Language;
import com.joutio.topic.problem.TopicProblem.InvalidTopicTitle;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.Set;
import java.util.stream.Stream;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Le titre qu'un joueur gagne en atteignant un palier du sujet, dans une langue. */
public record TopicTitle(@Enumerated(EnumType.STRING) Language language, @Enumerated(EnumType.STRING) TitleTier tier, String title) implements ValueObject {

    public TopicTitle {
        title = title.trim();
        if (title.isEmpty() || title.length() > 40) {
            throw new InvalidTopicTitle();
        }
    }

    /** Le titre d'un palier dans la langue, sinon en français, sinon aucun. */
    public static @Nullable String in(Set<TopicTitle> titles, TitleTier tier, Language language) {
        return Stream.of(language, Language.FR)
                .flatMap(it -> titles.stream().filter(title -> title.language() == it && title.tier() == tier))
                .map(TopicTitle::title).findFirst().orElse(null);
    }
}
