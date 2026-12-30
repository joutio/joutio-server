package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.game.GameFixtures;
import com.joutio.game.service.GameService;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

class SearchScreenTests extends ScreenTestSupport {

    @Autowired GameService games;

    @Test
    void wildcardsAreText() throws Exception {
        String unique = "w" + UUID.randomUUID().toString().substring(0, 6);
        PlayerIdentifier ada = player(unique + "_x");
        player(unique + "yx");
        topic("100% coton");
        topic("a_b");
        topic("ab");

        assertThat(screen(ada, "search?q={q}", unique + "_").path("players"))
                .extracting(it -> it.path("player").path("pseudonym").asString()).containsExactly(unique + "_x");
        // Dans un sujet, la ponctuation ne fait que séparer les mots, comme dans l'ancienne recherche.
        assertThat(names(screen(ada, "search?q={q}", "100%").path("topics"))).containsExactly("100% coton");
        assertThat(names(screen(ada, "search?q=a_b").path("topics"))).containsExactlyInAnyOrder("a_b", "ab");
        assertThat(screen(ada, "topics?q={q}", "%").path("topics").path("totalElements").asInt()).isEqualTo(3);
    }

    @Test
    void publishedTopicsAndPlayersContainTheTextWhateverTheCase() throws Exception {
        String unique = "Zq" + UUID.randomUUID().toString().substring(0, 5);
        PlayerIdentifier ada = player(unique + "Ada");
        PlayerIdentifier bob = player(unique + "Bob");
        PlayerIdentifier caro = player("Caro_" + unique);
        topic("Histoire " + unique);
        topicFollows.follow(ada, topic("Géo " + unique));
        topic("Brouillon " + unique, "ARTS", "DRAFT", ada.id(), 0, Instant.now());
        games.create(GameFixtures.played(topic("Autre")), GameFixtures.opponents(bob, caro), GameFixtures.questions());

        JsonNode screen = screen(ada, "search?q={q}", unique.toUpperCase());

        assertThat(names(screen.path("topics"))).containsExactly("Géo " + unique, "Histoire " + unique);
        assertThat(screen.path("players")).extracting(it -> it.path("player").path("pseudonym").asString() + " " + it.path("presence").asString())
                .containsExactly("Caro_" + unique + " OFFLINE", unique + "Ada OFFLINE", unique + "Bob OFFLINE");
    }

    @Test
    void everyWordIsFoundInAnyOrderWithoutAccentsNorCase() throws Exception {
        PlayerIdentifier ada = player();
        topic("Antiquité romaine");
        topic("Antiquité grecque");

        for (String text : new String[] {"romaine antiq", "ROMAINE, ANTIQUITE", "antiquite-romaine"}) {
            assertThat(names(screen(ada, "search?q={q}", text).path("topics"))).as(text).containsExactly("Antiquité romaine");
            JsonNode screen = screen(ada, "topics?q={q}", text);
            assertThat(names(screen.path("topics").path("content"))).as(text).containsExactly("Antiquité romaine");
            assertThat(TopicsScreenTests.count(screen, "HISTORY")).as(text).isEqualTo(1);
        }
        assertThat(screen(ada, "search?q=rome").path("topics")).isEmpty();
    }

    @Test
    void atMostTwelveOfEach() throws Exception {
        for (int i = 0; i < 13; i++) {
            topic("Douze " + i);
        }

        assertThat(screen(player(), "search?q=douze").path("topics")).hasSize(12);
    }

    @Test
    void aTextTooShortOrTooLongIsRefused() {
        PlayerIdentifier ada = player();
        assertThat(get(ada, "search?q=a")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(ada, "search?q=" + "a".repeat(101))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(ada, "search")).hasStatus(HttpStatus.BAD_REQUEST);
    }
}
