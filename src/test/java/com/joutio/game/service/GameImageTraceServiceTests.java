package com.joutio.game.service;

import static com.joutio.game.GameFixtures.ADA;
import static com.joutio.game.GameFixtures.BOB;
import static com.joutio.game.GameFixtures.HISTORY;
import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.GameFixtures;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class GameImageTraceServiceTests {

    @Autowired GameImageTraceService trace;
    @Autowired GameService games;

    @Test
    void aGameKeepsItsQuestionImagesItsBannerAndItsPictogram() {
        String banner = "http://media/banner-" + UUID.randomUUID();
        String pictogram = "http://media/pictogram-" + UUID.randomUUID();
        PlayedTopic played = new PlayedTopic(HISTORY, Map.of(Language.FR, new TopicName("Histoire")), TopicCategory.HISTORY, banner, pictogram,
                false, Set.of());
        games.create(played, GameFixtures.opponents(ADA, BOB), GameFixtures.illustratedQuestions());
        assertThat(trace.kept(List.of(banner, pictogram, "image-1.webp", "http://media/none"))).containsExactlyInAnyOrder(banner, pictogram, "image-1.webp");
    }
}
