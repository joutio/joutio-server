package com.joutio.moderation.valueobject;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.Wording;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlayedQuestionTests {

    static final Wording PLAYED = new Wording("Capitale ?", "Paris", "Lyon", "Lille", "Nice", null);

    final PlayedQuestion played = new PlayedQuestion(new GameIdentifier(UUID.randomUUID()), Language.EN, "Capitale ?",
            Map.of(Choice.A, "Paris", Choice.B, "Lyon", Choice.C, "Lille", Choice.D, "Nice"), Choice.A, "image.webp");

    @Test
    void theSameQuestionDoesNotDiffer() {
        assertThat(played.differsFrom(Map.of(Language.EN, PLAYED), Choice.A, "image.webp")).isFalse();
    }

    @Test
    void anotherCorrectAnswerImageOrRewordingDiffers() {
        assertThat(played.differsFrom(Map.of(Language.EN, PLAYED), Choice.B, "image.webp")).isTrue();
        assertThat(played.differsFrom(Map.of(Language.EN, PLAYED), Choice.A, null)).isTrue();
        assertThat(played.differsFrom(Map.of(Language.EN, new Wording("Capitale ?", "Rome", "Lyon", "Lille", "Nice", null)), Choice.A,
                "image.webp")).isTrue();
    }

    @Test
    void aLanguageNoLongerWrittenIsComparedInFrench() {
        assertThat(played.differsFrom(Map.of(Language.FR, PLAYED), Choice.A, "image.webp")).isFalse();
    }
}
