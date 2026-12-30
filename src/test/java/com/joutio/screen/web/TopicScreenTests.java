package com.joutio.screen.web;

import com.joutio.identity.identifier.AccountIdentifier;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.game.GameFixtures;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.Opponents;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

class TopicScreenTests extends ScreenTestSupport {

    @Autowired GameService games;

    @Test
    void anUnpublishedTopicIsNotFound() {
        PlayerIdentifier ada = player();
        for (TopicIdentifier topic : new TopicIdentifier[] {
                topic("Brouillon", "ARTS", "DRAFT", ada.id(), 0, Instant.now()),
                topic("Fermé", "ARTS", "DRAFT", UUID.randomUUID(), 0, Instant.now()),
                new TopicIdentifier(UUID.randomUUID())}) {
            assertThat(get(ada, "topics/{id}", topic.id())).hasStatus(HttpStatus.NOT_FOUND)
                    .bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:topic:notFound");
        }
    }

    @Test
    void theSheetShowsWhatThePlayerHasDoneInTheTopic() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        TopicIdentifier topic = topic("Histoire", "HISTORY", "PUBLISHED", ada.id(), 0, Instant.now());
        member(topic, ada, "CREATOR");
        jdbc.sql("insert into topic_titles (topic_id, language, tier, title) values (?, 'FR', 'BRONZE', 'Scribe')").param(topic.id()).update();
        topicFollows.follow(ada, topic);
        topicXp(bob, topic, 900);
        GameIdentifier duel = games.create(GameFixtures.played(topic), GameFixtures.opponents(ada, bob), GameFixtures.questions());
        games.forfeit(duel, bob);
        await().until(() -> jdbc.sql("select count(*) from duel_reward where game = ?").param(duel.id()).query(Long.class).single() == 2);
        GameIdentifier training = games.create(GameFixtures.played(topic), new Opponents(ada, new PlayerIdentifier(AccountIdentifier.SYSTEM.id()), 200, 200, BotDifficulty.EASY),
                GameFixtures.questions());

        JsonNode sheet = screen(ada, "topics/{id}", topic.id());

        assertThat(sheet.path("name").asString()).isEqualTo("Histoire");
        assertThat(sheet.path("description").isNull()).isTrue();
        assertThat(sheet.path("followers").asInt()).isEqualTo(1);
        assertThat(sheet.path("questions").asInt()).isZero();
        assertThat(sheet.path("following").asBoolean()).isTrue();
        assertThat(sheet.path("role").asString()).isEqualTo("CREATOR");
        assertThat(sheet.path("mastery").path("tier").asString()).isEqualTo("FER");
        assertThat(sheet.path("playedQuestions").asInt()).isZero();
        assertThat(sheet.path("leaderboard").path(0).path("player").path("playerId").asString()).isEqualTo(bob.id().toString());
        assertThat(sheet.path("leaderboard").path(0).path("rank").asInt()).isEqualTo(1);
        assertThat(sheet.path("me").path("rank").asInt()).isEqualTo(2);
        JsonNode recent = sheet.path("recentGames");
        assertThat(recent).hasSize(2);
        assertThat(recent.path(0).path("gameId").asString()).isEqualTo(training.id().toString());
        assertThat(recent.path(0).path("opponentType").asString()).isEqualTo("BOT");
        assertThat(recent.path(0).path("botDifficulty").asString()).isEqualTo("EASY");
        assertThat(recent.path(0).path("opponent").isNull()).isTrue();
        assertThat(recent.path(0).path("outcome").asString()).isEqualTo("IN_PROGRESS");
        assertThat(recent.path(0).path("xp").isNull()).isTrue();
        assertThat(recent.path(0).path("playedAt").asString()).isNotEmpty();
        assertThat(recent.path(1).path("opponent").path("playerId").asString()).isEqualTo(bob.id().toString());
        assertThat(recent.path(1).path("outcome").asString()).isEqualTo("WIN");
        assertThat(recent.path(1).path("xp").isNull()).isFalse();
        assertThat(recent.path(1).path("ratingChange").isNull()).isFalse();
        assertThat(sheet.path("titles")).hasSize(7);
        assertThat(sheet.path("titles").path(0).path("unlockedAt").isNull()).isFalse();
        assertThat(sheet.path("titles").path(1).path("title").asString()).isEqualTo("Scribe");
        assertThat(sheet.path("titles").path(1).path("xpThreshold").asInt()).isEqualTo(500);
        assertThat(sheet.path("titles").path(1).path("unlockedAt").isNull()).isTrue();
        assertThat(sheet.path("titles").path(1).path("worn").asBoolean()).isFalse();
    }

    @Test
    void theSheetSaysWhatItsReaderCanDoInTheWorkshop() throws Exception {
        PlayerIdentifier creator = player();
        PlayerIdentifier writer = player();
        PlayerIdentifier staff = player();
        accounts.grantStaff(new AccountIdentifier(staff.id()));
        TopicIdentifier topic = topic("Histoire", "HISTORY", "PUBLISHED", creator.id(), 0, Instant.now());
        member(topic, creator, "CREATOR");
        member(topic, writer, "WRITER");

        assertThat(actions(creator, topic)).containsExactlyInAnyOrder("EDIT", "UNPUBLISH", "ADD_QUESTION", "MANAGE_TEAM", "MODERATE");
        assertThat(actions(writer, topic)).containsExactlyInAnyOrder("ADD_QUESTION", "LEAVE");
        assertThat(actions(staff, topic)).containsExactlyInAnyOrder("EDIT", "UNPUBLISH", "ADD_QUESTION", "MANAGE_TEAM", "ADD_MEMBERS", "MODERATE",
                "CLOSE", "MARK_OFFICIAL");
        assertThat(screen(staff, "topics/{id}", topic.id()).path("role").isNull()).isTrue();
        assertThat(actions(player(), topic)).isEmpty();
    }

    void member(TopicIdentifier topic, PlayerIdentifier player, String role) {
        jdbc.sql("insert into topic_member (id, topic, player, role, added_at) values (?, ?, ?, ?, now())")
                .params(UUID.randomUUID(), topic.id(), player.id(), role).update();
    }

    List<String> actions(PlayerIdentifier me, TopicIdentifier topic) throws Exception {
        return screen(me, "topics/{id}", topic.id()).path("actions").valueStream().map(JsonNode::asString).toList();
    }

    @Test
    void anUnratedDuelHasNoRatingChangeAndAVanishedOpponentIsAbsent() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        TopicIdentifier topic = topic("Histoire");
        GameIdentifier duel = games.create(GameFixtures.played(topic), GameFixtures.opponents(ada, bob), GameFixtures.questions());
        games.forfeit(duel, bob);
        await().until(() -> jdbc.sql("select count(*) from duel_reward where game = ?").param(duel.id()).query(Long.class).single() == 2);
        jdbc.sql("update duel_reward set rated = false where game = ?").param(duel.id()).update();
        jdbc.sql("delete from player where id = ?").param(bob.id()).update();

        JsonNode game = screen(ada, "topics/{id}", topic.id()).path("recentGames").path(0);

        assertThat(game.path("xp").isNull()).isFalse();
        assertThat(game.path("ratingChange").isNull()).isTrue();
        assertThat(game.path("opponent").isNull()).isTrue();
        assertThat(game.path("opponentType").asString()).isEqualTo("HUMAN");
    }
}
