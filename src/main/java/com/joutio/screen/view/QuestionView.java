package com.joutio.screen.view;

import com.joutio.game.entity.Round;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.Wording;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.valueobject.Difficulty;
import java.util.Map;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/** La question d'une manche dans la langue du joueur, à défaut en français. */
public record QuestionView(QuestionIdentifier questionId, String text, Map<Choice, String> answers, @Nullable String imageUrl,
                           @Nullable String imageAlt, @Nullable Difficulty difficulty) {

    public static QuestionView of(Round round, Language language) {
        Wording wording = wordingIn(round, language);
        return new QuestionView(round.getQuestion().getId(), wording.text(),
                Map.of(Choice.A, wording.a(), Choice.B, wording.b(), Choice.C, wording.c(), Choice.D, wording.d()),
                round.getImageUrl(), wording.imageAlt(), round.getDifficulty());
    }

    /** La langue d'un joueur a pu changer depuis le tirage, et une question peut n'exister que dans l'autre. */
    private static Wording wordingIn(Round round, Language language) {
        Map<Language, Wording> wordings = round.getWordings();
        return Stream.of(language, Language.FR)
                .filter(wordings::containsKey)
                .map(wordings::get)
                .findFirst()
                .orElseGet(() -> wordings.values().iterator().next());
    }
}
