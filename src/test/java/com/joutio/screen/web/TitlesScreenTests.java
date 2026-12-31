package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.collection.service.LoadoutService;
import com.joutio.collection.valueobject.WornTitle;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class TitlesScreenTests extends PlayersScreenTestSupport {

    @Autowired LoadoutService loadouts;

    private static java.util.List<String> titles(JsonNode screen) {
        return screen.path("titles").path("content").valueStream()
                .map(it -> it.path("topic").path("name").asString() + " " + it.path("tier").asString()).toList();
    }

    @Test
    void theWornTitleAndEachUnlockedTitleAreNamedFilteredAndSorted() throws Exception {
        PlayerIdentifier ada = player();
        TopicIdentifier rome = topic("Rome");
        UUID romeProgress = topicGames(ada, rome, 1, 600);
        UUID jazzProgress = topicGames(ada, topic("Jazz"), 1, 10);
        Instant now = Instant.now();
        title(romeProgress, "FER", now.minus(3, ChronoUnit.DAYS));
        title(jazzProgress, "FER", now.minus(2, ChronoUnit.DAYS));
        title(romeProgress, "BRONZE", now.minus(1, ChronoUnit.DAYS));
        loadouts.wearTitle(ada, new WornTitle(rome, TitleTier.BRONZE));
        customTitle(rome, "FR", "BRONZE", "Légionnaire");

        JsonNode screen = screen(ada, "titles");

        assertThat(screen.path("equipped").path("topic").path("name").asString()).isEqualTo("Rome");
        assertThat(screen.path("equipped").path("tier").asString()).isEqualTo("BRONZE");
        assertThat(titles(screen)).containsExactly("Rome BRONZE", "Jazz FER", "Rome FER");
        assertThat(titles(screen(ada, "titles?sort=OLDEST"))).containsExactly("Rome FER", "Jazz FER", "Rome BRONZE");
        assertThat(titles(screen(ada, "titles?tier=FER"))).containsExactly("Jazz FER", "Rome FER");
        assertThat(titles(screen(ada, "titles?tier=FER&sort=OLDEST&size=1&page=1"))).containsExactly("Jazz FER");
        assertThat(screen(ada, "titles?size=2").path("titles").path("totalElements").asInt()).isEqualTo(3);
        assertThat(screen.path("equipped").path("title").asString()).isEqualTo("Légionnaire");
        assertThat(screen.path("titles").path("content").path(0).path("title").asString()).isEqualTo("Légionnaire");
        assertThat(screen.path("titles").path("content").path(1).path("title").isNull()).isTrue();
        assertThat(screen(player(), "titles").path("equipped").isNull()).isTrue();
    }

    @Test
    void theSearchReadsTheTitleAndTheTopicWithoutAccentsAndCountsWhatItFinds() throws Exception {
        PlayerIdentifier ada = player();
        TopicIdentifier rome = topic("Rome");
        UUID romeProgress = topicGames(ada, rome, 1, 600);
        UUID jazzProgress = topicGames(ada, topic("Jazz"), 1, 10);
        Instant now = Instant.now();
        title(romeProgress, "FER", now.minus(3, ChronoUnit.DAYS));
        title(jazzProgress, "FER", now.minus(2, ChronoUnit.DAYS));
        title(romeProgress, "BRONZE", now.minus(1, ChronoUnit.DAYS));
        customTitle(rome, "FR", "BRONZE", "Légionnaire");

        assertThat(titles(screen(ada, "titles?q=legion"))).containsExactly("Rome BRONZE");
        assertThat(titles(screen(ada, "titles?q=rome legion"))).containsExactly("Rome BRONZE");
        assertThat(titles(screen(ada, "titles?q=ROME&sort=OLDEST"))).containsExactly("Rome FER", "Rome BRONZE");
        assertThat(titles(screen(ada, "titles?q=rome&tier=FER"))).containsExactly("Rome FER");
        assertThat(titles(screen(ada, "titles?q=jazz legion"))).isEmpty();
        JsonNode second = screen(ada, "titles?q=rome&size=1&page=1");
        assertThat(titles(second)).containsExactly("Rome FER");
        assertThat(second.path("titles").path("totalElements").asInt()).isEqualTo(2);
    }
}
