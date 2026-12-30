package com.joutio.topic.valueobject;

import com.joutio.shared.valueobject.Language;
import java.util.EnumMap;
import java.util.Map;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Une question dans une langue, telle que l'atelier la lit. */
public record QuestionContent(Language language, String text, Map<Choice, String> answers, @Nullable String imageAlt) implements ValueObject {

    public static Map<Language, QuestionContent> of(Map<Language, Wording> wordings) {
        Map<Language, QuestionContent> contents = new EnumMap<>(Language.class);
        wordings.forEach((language, wording) -> contents.put(language, new QuestionContent(language, wording.text(),
                new EnumMap<>(Map.of(Choice.A, wording.a(), Choice.B, wording.b(), Choice.C, wording.c(), Choice.D, wording.d())),
                wording.imageAlt())));
        return contents;
    }
}
