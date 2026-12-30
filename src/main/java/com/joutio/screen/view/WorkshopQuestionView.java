package com.joutio.screen.view;

import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.valueobject.Choice;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.Wording;
import org.jspecify.annotations.Nullable;
import java.util.Map;
import java.util.stream.Stream;

/** Une question de l'atelier dans la langue du lecteur : à défaut le français, puis la première langue écrite. */
public record WorkshopQuestionView(QuestionIdentifier questionId, String text, Map<Choice, String> answers, @Nullable String imageUrl,
                                   @Nullable String imageAlt) {

    public static WorkshopQuestionView of(QuestionIdentifier id, Map<Language, Wording> wordings, @Nullable String imageUrl, Language language) {
        Wording wording = Stream.concat(Stream.of(language, Language.FR), wordings.keySet().stream())
                .filter(wordings::containsKey)
                .map(wordings::get)
                .findFirst()
                .orElseThrow();
        return new WorkshopQuestionView(id, wording.text(),
                Map.of(Choice.A, wording.a(), Choice.B, wording.b(), Choice.C, wording.c(), Choice.D, wording.d()), imageUrl,
                wording.imageAlt());
    }
}
