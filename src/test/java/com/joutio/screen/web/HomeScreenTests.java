package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

class HomeScreenTests extends ScreenTestSupport {

    @Test
    void aNewPlayerHasAnEmptyHome() throws Exception {
        PlayerIdentifier ada = player("Ada_" + UUID.randomUUID().toString().substring(0, 6));

        JsonNode home = screen(ada, "home");

        assertThat(home.path("premium").asBoolean()).isFalse();
        assertThat(home.path("rating").isNull()).isTrue();
        assertThat(home.path("streak").asInt()).isZero();
        assertThat(home.path("trending")).isEmpty();
        assertThat(home.path("fresh")).isEmpty();
        JsonNode followed = screen(ada, "home/followed");
        assertThat(followed.path("universes")).isEmpty();
        assertThat(followed.path("total").asInt()).isZero();
        assertThat(followed.path("topics").path("empty").asBoolean()).isTrue();
    }

    @Test
    void theHeaderShowsPseudonymPremiumRatingAndStreakWithNamesInThePlayerLanguage() throws Exception {
        String pseudonym = "Ada_" + UUID.randomUUID().toString().substring(0, 6);
        PlayerIdentifier ada = player(pseudonym);
        players.updateLanguage(ada, Language.EN);
        accounts.grantPremium(new AccountIdentifier(ada.id()), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        jdbc.sql("insert into player_rating (id, player, rating, peak_rating, rated_games, version) values (?, ?, 1340, 1340, 4, 0)").params(UUID.randomUUID(), ada.id()).update();
        jdbc.sql("insert into player_statistics (id, player, wins, draws, losses, win_streak, best_win_streak, best_score, perfect_duels, fast_answers, illustrated_answers, day_streak, best_day_streak, last_active_day, version) values (?, ?, 4, 0, 0, 4, 4, 0, 0, 0, 0, 3, 3, ?, 0)")
                .params(UUID.randomUUID(), ada.id(), LocalDate.now(ZoneId.of("Europe/Paris"))).update();
        name(topic("Histoire"), "EN", "History");

        JsonNode home = screen(ada, "home");

        assertThat(home.path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(home.path("premium").asBoolean()).isTrue();
        assertThat(home.path("rating").asInt()).isEqualTo(1340);
        assertThat(home.path("streak").asInt()).isEqualTo(3);
        assertThat(names(home.path("trending"))).containsExactly("History");
    }

    @Test
    void thePseudonymIsAbsentUntilTheProfileIsWritten() throws Exception {
        PlayerIdentifier ada = player();
        jdbc.sql("delete from player where id = ?").param(ada.id()).update();

        assertThat(screen(ada, "home").path("pseudonym").isNull()).isTrue();
    }

    @Test
    void trendingFollowsTheLastDay() throws Exception {
        UUID creator = UUID.randomUUID();
        topic("Zoologie", "NATURE", "PUBLISHED", creator, 1, Instant.now());
        topic("Astronomie", "SCIENCE", "PUBLISHED", creator, 1, Instant.now());
        topic("Cinéma", "MOVIES", "PUBLISHED", creator, 500, Instant.now());
        TopicIdentifier today = topic("Jazz", "MUSIC", "PUBLISHED", creator, 3, Instant.now());
        TopicIdentifier old = topic("Rugby", "SPORTS", "PUBLISHED", creator, 2, Instant.now());
        topic("Brouillon", "SPORTS", "DRAFT", creator, 900, Instant.now());
        TopicIdentifier english = topic("Biology", "SCIENCE", "PUBLISHED", creator, 1, Instant.now());
        jdbc.sql("update topic_names set language = 'EN' where topic_id = ?").param(english.id()).update();
        played(today, 2, 23);
        played(old, 5, 25);

        assertThat(names(screen(player(), "home").path("trending")))
                .containsExactly("Jazz", "Cinéma", "Rugby", "Astronomie", "Biology", "Zoologie");
    }

    @Test
    void theRailsHoldTenPublishedTopicsAndFreshOnesComeFirst() throws Exception {
        for (int i = 0; i < 11; i++) {
            topic("Sujet " + i, "GENERAL", "PUBLISHED", UUID.randomUUID(), 0, Instant.now().minus(i, ChronoUnit.DAYS));
        }

        JsonNode home = screen(player(), "home");

        assertThat(home.path("trending")).hasSize(10);
        assertThat(names(home.path("fresh"))).hasSize(10).startsWith("Sujet 0", "Sujet 1").doesNotContain("Sujet 10");
    }

    @Test
    void theFollowedPageKeepsTheChosenUniversesAndCountsAllOfThem() throws Exception {
        PlayerIdentifier ada = player();
        UUID creator = UUID.randomUUID();
        topicFollows.follow(ada, topic("Zeus", "HISTORY", "PUBLISHED", creator, 0, Instant.now()));
        topicFollows.follow(ada, topic("Athènes", "HISTORY", "PUBLISHED", creator, 0, Instant.now()));
        topicFollows.follow(ada, topic("Rugby", "SPORTS", "PUBLISHED", creator, 0, Instant.now()));
        topicFollows.follow(ada, topic("Brouillon", "ARTS", "DRAFT", creator, 0, Instant.now()));
        topic("Pas suivi", "ARTS", "PUBLISHED", creator, 0, Instant.now());

        JsonNode followed = screen(ada, "home/followed?categories=HISTORY");

        assertThat(followed.path("universes")).extracting(it -> it.path("category").asString() + " " + it.path("count").asInt())
                .containsExactly("HISTORY 2", "SPORTS 1");
        assertThat(followed.path("total").asInt()).isEqualTo(3);
        assertThat(followed.path("topics").path("totalElements").asInt()).isEqualTo(2);
        assertThat(names(followed.path("topics").path("content"))).containsExactly("Athènes", "Zeus");
        JsonNode second = screen(ada, "home/followed?size=2&page=1");
        assertThat(second.path("topics").path("pageNumber").asInt()).isEqualTo(1);
        assertThat(names(second.path("topics").path("content"))).containsExactly("Zeus");
    }

    @Test
    void aPageOutOfBoundsIsRefused() throws Exception {
        PlayerIdentifier ada = player();
        assertThat(get(ada, "home/followed?size=51")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(ada, "home/followed?size=0")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(get(ada, "home/followed?page=-1")).hasStatus(HttpStatus.BAD_REQUEST);
    }
}
