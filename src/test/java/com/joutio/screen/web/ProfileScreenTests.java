package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

class ProfileScreenTests extends PlayersScreenTestSupport {

    @Autowired LockerService lockers;

    @Test
    void aNewPlayerHasAnEmptyProfile() throws Exception {
        String pseudonym = unique("Ada");
        PlayerIdentifier ada = player(pseudonym);

        JsonNode profile = screen(ada, "profile");

        assertThat(profile.path("player").path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(profile.path("rating").isNull()).isTrue();
        assertThat(profile.path("peakRating").asInt()).isEqualTo(200);
        assertThat(profile.path("equippedTitle").isNull()).isTrue();
        assertThat(profile.path("games").asInt()).isZero();
        assertThat(profile.path("statistics").path("currentStreak").asInt()).isZero();
        assertThat(profile.path("statistics").path("topics").path("segments")).isEmpty();
        assertThat(profile.path("statistics").path("topics").path("otherGames").asInt()).isZero();
        assertThat(profile.path("badges").path("earnedCount").asInt()).isZero();
        assertThat(profile.path("badges").path("totalCount").asInt()).isEqualTo(88);
        assertThat(profile.path("badges").path("badges")).hasSize(16);
        assertThat(profile.path("recentTitles")).isEmpty();
        assertThat(profile.path("recentGames")).isEmpty();
    }

    @Test
    void everyBadgeShowsItsCounterAndItsTiersFamilyByFamily() throws Exception {
        PlayerIdentifier ada = player();
        duels(ada, 200, 200, 0, 4, 0, 0, 0, 0);
        jdbc.sql("insert into player_progress_badges (player_progress_id, badge, tier, earned_at) select id, 'DUELIST', 'FER', now() from player_progress where player = ?")
                .param(ada.id()).update();

        JsonNode collection = screen(ada, "profile").path("badges");

        assertThat(collection.path("earnedCount").asInt()).isEqualTo(1);
        assertThat(collection.path("badges")).extracting(it -> it.path("code").asString())
                .startsWith("DUELIST", "WINNER", "MASTER", "FIRST_WIN", "LIGHTNING", "PERFECT", "STREAK_MASTER", "SERIES");
        JsonNode duelist = collection.path("badges").path(0);
        assertThat(duelist.path("type").asString()).isEqualTo("LADDER");
        assertThat(duelist.path("family").asString()).isEqualTo("VOLUME");
        assertThat(duelist.path("metric").asString()).isEqualTo("HUMAN_DUELS");
        assertThat(duelist.path("current").asInt()).isEqualTo(4);
        assertThat(duelist.path("tiers")).hasSize(7);
        assertThat(duelist.path("tiers").path(1).path("target").asInt()).isEqualTo(5);
        assertThat(duelist.path("tiers").path(0).path("earnedAt").isNull()).isFalse();
        assertThat(duelist.path("tiers").path(1).path("earnedAt").isNull()).isTrue();
    }

    @Test
    void aProfileNotYetWrittenHasNoIdentityAndCannotBeEdited() throws Exception {
        PlayerIdentifier ada = player();
        jdbc.sql("delete from player where id = ?").param(ada.id()).update();

        JsonNode profile = screen(ada, "profile");

        assertThat(profile.path("player").isNull()).isTrue();
        assertThat(profile.path("bio").isNull()).isTrue();
        assertThat(get(ada, "profile/edit")).hasStatus(HttpStatus.NOT_FOUND).bodyJson()
                .extractingPath("$.type").isEqualTo("urn:joutio:profile:notFound");
    }

    @Test
    void theCountersShowTheRatingOnceRatedAndEveryDuel() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        duels(ada, 240, 260, 2, 2, 1, 1, 2, 5);
        follows.follow(bob, ada);
        follows.follow(ada, bob);
        settled();

        JsonNode profile = screen(ada, "profile");

        assertThat(profile.path("rating").asInt()).isEqualTo(240);
        assertThat(profile.path("peakRating").asInt()).isEqualTo(260);
        assertThat(profile.path("games").asInt()).isEqualTo(4);
        assertThat(profile.path("followers").asInt()).isEqualTo(1);
        assertThat(profile.path("following").asInt()).isEqualTo(1);
        JsonNode statistics = profile.path("statistics");
        assertThat(statistics.path("currentStreak").asInt()).isEqualTo(2);
        assertThat(statistics.path("wins").asInt()).isEqualTo(2);
        assertThat(statistics.path("draws").asInt()).isEqualTo(1);
        assertThat(statistics.path("losses").asInt()).isEqualTo(1);
    }

    @Test
    void theDonutGroupsTheOtherTopics() throws Exception {
        PlayerIdentifier ada = player();
        duels(ada, 200, 200, 0, 25, 0, 0, 0, 0);
        for (int i = 1; i <= 6; i++) {
            topicGames(ada, topic("Sujet " + i), i, 10);
        }

        JsonNode donut = screen(ada, "profile").path("statistics").path("topics");

        assertThat(donut.path("segments")).extracting(it -> it.path("topic").path("name").asString() + " " + it.path("games").asInt())
                .containsExactly("Sujet 6 6", "Sujet 5 5", "Sujet 4 4", "Sujet 3 3", "Sujet 2 2");
        assertThat(donut.path("otherGames").asInt()).isEqualTo(5);
    }

    @Test
    void aTopicThatNoLongerExistsKeepsItsSegmentAndItsTitleWithoutAName() throws Exception {
        PlayerIdentifier ada = player();
        duels(ada, 200, 200, 0, 1, 0, 0, 0, 0);
        TopicIdentifier gone = new TopicIdentifier(UUID.randomUUID());
        title(topicGames(ada, gone, 1, 10), "FER", Instant.now());

        JsonNode profile = screen(ada, "profile");

        JsonNode segment = profile.path("statistics").path("topics").path("segments").path(0);
        assertThat(segment.path("topic").isNull()).isTrue();
        assertThat(segment.path("topicId").asString()).isEqualTo(gone.id().toString());
        assertThat(profile.path("recentTitles").path(0).path("topic").isNull()).isTrue();
    }

    @Test
    void theWornTitleAndTheFiveLatestTitlesAreNamed() throws Exception {
        PlayerIdentifier ada = player();
        TopicIdentifier rome = topic("Rome");
        UUID progress = topicGames(ada, rome, 1, 45_000);
        int days = 7;
        for (TitleTier tier : TitleTier.values()) {
            title(progress, tier.name(), Instant.now().minus(days--, ChronoUnit.DAYS));
        }
        lockers.wearTitle(ada, new WornTitle(rome, TitleTier.OR));
        customTitle(rome, "FR", "OR", "Consul");

        JsonNode profile = screen(ada, "profile");

        assertThat(profile.path("equippedTitle").path("tier").asString()).isEqualTo("OR");
        assertThat(profile.path("equippedTitle").path("topic").path("name").asString()).isEqualTo("Rome");
        assertThat(profile.path("equippedTitle").path("title").asString()).isEqualTo("Consul");
        assertThat(profile.path("recentTitles").path(3).path("title").asString()).isEqualTo("Consul");
        assertThat(profile.path("recentTitles")).extracting(it -> it.path("tier").asString())
                .containsExactly("DIAMANT", "EMERAUDE", "PLATINE", "OR", "ARGENT");
    }

    @Test
    void theTenLatestGamesAreShown() throws Exception {
        PlayerIdentifier ada = player();
        TopicIdentifier rome = topic("Rome");
        for (int i = 0; i < 11; i++) {
            trained(ada, rome);
        }

        assertThat(screen(ada, "profile").path("recentGames")).hasSize(10);
    }

    @Test
    void theEditFormStartsFromTheProfile() throws Exception {
        String pseudonym = unique("Ada");
        PlayerIdentifier ada = player(pseudonym);

        JsonNode edit = screen(ada, "profile/edit");

        assertThat(edit.path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(edit.path("bio").isNull()).isTrue();
        assertThat(edit.path("avatar").isNull()).isTrue();
    }

    @Test
    void thePlayedTopicsComeWithTheMostGamesFirstAndCarryTheirTier() throws Exception {
        PlayerIdentifier ada = player();
        topicGames(ada, topic("Rare"), 2, 10);
        topicGames(ada, topic("Fréquent"), 7, 500);

        JsonNode topics = screen(ada, "profile/topics");

        assertThat(topics.path("totalElements").asInt()).isEqualTo(2);
        assertThat(topics.path("content")).extracting(it -> it.path("topic").path("name").asString() + " " + it.path("games").asInt()
                + " " + it.path("xp").asInt() + " " + it.path("tier").asString())
                .containsExactly("Fréquent 7 500 BRONZE", "Rare 2 10 FER");
        assertThat(screen(ada, "profile/topics?size=1&page=1").path("content")).hasSize(1);
        assertThat(get(ada, "profile/topics?size=51")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theStreakCoversTheLast365DaysByDefault() throws Exception {
        PlayerIdentifier ada = player();
        duels(ada, 200, 200, 0, 0, 0, 0, 3, 9);
        reward(ada, today());
        reward(ada, today());
        reward(ada, today().minusDays(364));
        reward(ada, today().minusDays(400));

        JsonNode streak = screen(ada, "profile/streak");

        assertThat(streak.path("from").asString()).isEqualTo(today().minusDays(364).toString());
        assertThat(streak.path("to").asString()).isEqualTo(today().toString());
        assertThat(streak.path("currentStreak").asInt()).isEqualTo(3);
        assertThat(streak.path("longestStreak").asInt()).isEqualTo(9);
        assertThat(streak.path("totalActiveDays").asInt()).isEqualTo(3);
        assertThat(streak.path("days")).extracting(it -> it.path("date").asString() + " " + it.path("games").asInt())
                .containsExactly(today().minusDays(364) + " 1", today() + " 2");
        assertThat(streak.path("micah").path("unlocked").asBoolean()).isFalse();
        assertThat(streak.path("micah").path("progress").asInt()).isEqualTo(3);
        JsonNode ended = screen(ada, "profile/streak?to=" + today().minusDays(10));
        assertThat(ended.path("from").asString()).isEqualTo(today().minusDays(374).toString());
    }

    @Test
    void aTooWideRangeIsRefused() throws Exception {
        PlayerIdentifier ada = player();

        assertThat(get(ada, "profile/streak?from=" + today().minusDays(366))).hasStatusOk();
        for (String range : new String[] {"from=" + today().minusDays(367), "from=" + today() + "&to=" + today().minusDays(1)}) {
            assertThat(get(ada, "profile/streak?" + range)).hasStatus(HttpStatus.BAD_REQUEST).bodyJson()
                    .extractingPath("$.type").isEqualTo("urn:joutio:profile:invalidActivityRange");
        }
    }
}
