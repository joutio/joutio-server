package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

class TopicsScreenTests extends ScreenTestSupport {

    static int count(JsonNode screen, String category) {
        return screen.path("universes").valueStream().filter(it -> it.path("category").asString().equals(category))
                .findFirst().orElseThrow().path("count").asInt();
    }

    @Test
    void universesIgnoreTheirOwnFilter() throws Exception {
        UUID creator = UUID.randomUUID();
        topic("Rome antique", "HISTORY", "PUBLISHED", creator, 0, Instant.now());
        topic("Romans", "LITERATURE", "PUBLISHED", creator, 0, Instant.now());
        topic("Rugby", "SPORTS", "PUBLISHED", creator, 0, Instant.now());
        topic("Rome brouillon", "ARTS", "DRAFT", creator, 0, Instant.now());

        JsonNode screen = screen(player(), "topics?q=ROM&categories=HISTORY&categories=SPORTS");

        assertThat(screen.path("universes")).hasSize(17);
        assertThat(count(screen, "HISTORY")).isEqualTo(1);
        assertThat(count(screen, "LITERATURE")).isEqualTo(1);
        assertThat(count(screen, "SPORTS")).isZero();
        assertThat(count(screen, "ARTS")).isZero();
        assertThat(names(screen.path("topics").path("content"))).containsExactly("Rome antique");
        assertThat(screen.path("topics").path("totalElements").asInt()).isEqualTo(1);
    }

    @Test
    void theTextIsReadInEveryLanguageOfTheNames() throws Exception {
        name(topic("Grèce antique"), "EN", "Ancient Greece");
        topic("Rugby");

        assertThat(names(screen(player(), "topics?q=ancient gre").path("topics").path("content"))).containsExactly("Grèce antique");
    }

    @Test
    void myTopicsAreThePublishedOnesICreated() throws Exception {
        PlayerIdentifier ada = player();
        topic("Le mien", "ARTS", "PUBLISHED", ada.id(), 0, Instant.now());
        topic("Mon brouillon", "ARTS", "DRAFT", ada.id(), 0, Instant.now());
        topic("Un autre", "ARTS", "PUBLISHED", UUID.randomUUID(), 0, Instant.now());

        JsonNode screen = screen(ada, "topics?scope=MINE");

        assertThat(names(screen.path("topics").path("content"))).containsExactly("Le mien");
        assertThat(count(screen, "ARTS")).isEqualTo(1);
    }

    @Test
    void noFollowGivesAnEmptyPage() throws Exception {
        topic("Rugby");

        JsonNode screen = screen(player(), "topics?scope=FOLLOWED");

        assertThat(screen.path("topics").path("content")).isEmpty();
        assertThat(screen.path("universes")).hasSize(17).allMatch(it -> it.path("count").asInt() == 0);
    }

    @Test
    void eachSortIsDescending() throws Exception {
        PlayerIdentifier ada = player();
        UUID creator = UUID.randomUUID();
        TopicIdentifier followed = topic("Suivi", "ARTS", "PUBLISHED", creator, 1, Instant.now().minus(3, ChronoUnit.DAYS));
        topic("Joué", "ARTS", "PUBLISHED", creator, 9, Instant.now().minus(2, ChronoUnit.DAYS));
        topic("Récent", "ARTS", "PUBLISHED", creator, 0, Instant.now());
        topicFollows.follow(ada, followed);
        topicFollows.follow(player(), followed);

        assertThat(names(screen(ada, "topics").path("topics").path("content"))).first().isEqualTo("Joué");
        assertThat(names(screen(ada, "topics?sort=POPULAR").path("topics").path("content"))).first().isEqualTo("Suivi");
        assertThat(names(screen(ada, "topics?sort=MOST_PLAYED").path("topics").path("content"))).containsExactly("Joué", "Suivi", "Récent");
        assertThat(names(screen(ada, "topics?sort=RECENT").path("topics").path("content"))).containsExactly("Récent", "Joué", "Suivi");
        assertThat(names(screen(ada, "topics?scope=FOLLOWED").path("topics").path("content"))).containsExactly("Suivi");
    }

    @Test
    void aTooLongTextOrAPageTooLargeIsRefused() throws Exception {
        PlayerIdentifier ada = player();
        assertThat(get(ada, "topics?q=" + "a".repeat(101))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(ada, "topics?size=51")).hasStatus(HttpStatus.BAD_REQUEST);
    }
}
