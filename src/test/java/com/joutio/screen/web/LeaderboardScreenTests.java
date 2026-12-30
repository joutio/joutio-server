package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
import com.joutio.player.valueobject.Country;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

class LeaderboardScreenTests extends ScreenTestSupport {

    @Autowired FollowService follows;

    @Test
    void aMissingPlayerDoesNotShiftTheRanks() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier gone = player();
        PlayerIdentifier bob = player();
        TopicIdentifier topic = topic("Rome");
        topicXp(ada, topic, 900);
        topicXp(gone, topic, 800);
        topicXp(bob, topic, 700);
        jdbc.sql("delete from player where id = ?").param(gone.id()).update();

        JsonNode screen = screen(bob, "topics/{id}/leaderboard", topic.id());

        assertThat(screen.path("rows").path("content")).extracting(it -> it.path("rank").asInt() + " " + it.path("xp").asInt())
                .containsExactly("1 900", "3 700");
        assertThat(screen.path("rows").path("totalElements").asInt()).isEqualTo(3);
        assertThat(screen.path("me").path("rank").asInt()).isEqualTo(3);
        JsonNode second = screen(bob, "topics/{id}/leaderboard?size=1&page=2", topic.id());
        assertThat(second.path("rows").path("content").path(0).path("rank").asInt()).isEqualTo(3);
    }

    @Test
    void aMonthlyLeaderboardDefaultsToTheCurrentMonthAndShowsMyRow() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier me = player();
        players.updateCountry(me, new Country("FR"));
        players.updateCountry(ada, new Country("FR"));
        TopicIdentifier topic = topic("Rome");
        topicXp(ada, topic, 900);
        topicXp(me, topic, 100);

        JsonNode screen = screen(me, "topics/{id}/leaderboard?period=MONTHLY&scope=COUNTRY&size=1", topic.id());

        assertThat(screen.path("period").asString()).isEqualTo("MONTHLY");
        assertThat(screen.path("month").asString()).isEqualTo(YearMonth.now(ZoneOffset.UTC).toString());
        assertThat(screen.path("country").asString()).isEqualTo("FR");
        assertThat(screen.path("topic").path("name").asString()).isEqualTo("Rome");
        assertThat(screen.path("rows").path("content")).hasSize(1);
        assertThat(screen.path("me").path("rank").asInt()).isEqualTo(2);
        assertThat(screen.path("me").path("xp").asInt()).isEqualTo(100);
        assertThat(screen(me, "topics/{id}/leaderboard?period=MONTHLY&month=2020-01", topic.id()).path("me").isNull()).isTrue();
    }

    @Test
    void allTimeHasNoMonthAndTheFollowingScopeKeepsThePlayerAndThoseTheyFollow() throws Exception {
        PlayerIdentifier me = player();
        PlayerIdentifier friend = player();
        TopicIdentifier topic = topic("Rome");
        topicXp(player(), topic, 900);
        topicXp(friend, topic, 500);
        topicXp(me, topic, 100);
        follows.follow(me, friend);

        JsonNode screen = screen(me, "topics/{id}/leaderboard?scope=FOLLOWING&month=2020-01", topic.id());

        assertThat(screen.path("month").isNull()).isTrue();
        assertThat(screen.path("country").isNull()).isTrue();
        assertThat(screen.path("rows").path("content")).extracting(it -> it.path("xp").asInt()).containsExactly(500, 100);
        assertThat(screen.path("me").path("rank").asInt()).isEqualTo(2);
    }

    @Test
    void anUnknownTopicOrAWrongMonthIsRefused() {
        PlayerIdentifier ada = player();
        assertThat(get(ada, "topics/{id}/leaderboard", UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:topic:notFound");
        assertThat(get(ada, "topics/{id}/leaderboard?month=2026-13", topic("Rome").id())).hasStatus(HttpStatus.BAD_REQUEST);
    }
}
