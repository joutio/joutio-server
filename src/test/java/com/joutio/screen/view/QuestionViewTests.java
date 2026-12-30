package com.joutio.screen.view;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.game.entity.Round;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.Wording;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class QuestionViewTests {

    /** La langue d'un joueur peut changer après le tirage : la question reste lisible. */
    @ParameterizedTest
    @CsvSource({"FR, EN", "EN, FR"})
    void aQuestionWithoutTheLanguageOfTheReaderIsShownInTheOneItHas(Language written, Language read) {
        var question = new Question(new QuestionIdentifier(UUID.randomUUID()), new TopicIdentifier(UUID.randomUUID()), new PlayerIdentifier(UUID.randomUUID()),
                Map.of(written, new Wording("Text", "a", "b", "c", "d", null)), Choice.A, null, Instant.EPOCH);
        assertThat(QuestionView.of(new Round(1, question, null), read).text()).isEqualTo("Text");
    }
}
