package com.joutio.moderation.valueobject;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.Wording;
import java.util.Map;
import java.util.Objects;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** La question telle qu'un joueur l'a jouée, lue dans sa partie, dans la langue {@code language}. */
public record PlayedQuestion(GameIdentifier game, Language language, String text, Map<Choice, String> answers, Choice correct,
                             @Nullable String imageUrl) implements ValueObject {

    /** La question n'est plus celle qui a été jouée : bonne réponse, image, ou énoncé et réponses dans la langue jouée. */
    public boolean differsFrom(Map<Language, Wording> current, Choice currentCorrect, @Nullable String currentImage) {
        Wording now = current.getOrDefault(language, current.get(Language.FR));
        return correct != currentCorrect || !Objects.equals(imageUrl, currentImage) || now == null || !now.text().equals(text)
                || !Map.of(Choice.A, now.a(), Choice.B, now.b(), Choice.C, now.c(), Choice.D, now.d()).equals(answers);
    }
}
