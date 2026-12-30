package com.joutio.screen.web;

import com.joutio.identity.identifier.AccountIdentifier;
import static com.joutio.topic.TopicFixtures.draft;
import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.game.GameFixtures;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.service.ChallengeService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.Wording;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class ShellScreenTests extends PlayersScreenTestSupport {

    @Autowired ChallengeService challenges;
    @Autowired RoomService rooms;
    @Autowired TopicService workshop;
    @Autowired QuestionService questions;

    @Test
    void theShellOffersTheLatestReceivedRematchWithItsAuthorAndTopic() throws Exception {
        PlayerIdentifier me = player();
        String pseudonym = unique("Bob");
        PlayerIdentifier bob = player(pseudonym);
        TopicIdentifier rome = topic("Rome");
        ChallengeIdentifier rematch = challenges.issue(bob, me, rome, wonBy(bob, me, rome));

        JsonNode incoming = screen(me, "shell").path("incomingRematch");

        assertThat(incoming.path("challengeId").asString()).isEqualTo(rematch.id().toString());
        assertThat(incoming.path("challenger").path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(incoming.path("topic").path("name").asString()).isEqualTo("Rome");
        assertThat(incoming.path("expiresAt").asString()).isNotEmpty();
    }

    @Test
    void anExpiredRematchIsNotShown() throws Exception {
        PlayerIdentifier me = player();
        PlayerIdentifier bob = player();
        TopicIdentifier rome = topic("Rome");
        ChallengeIdentifier rematch = challenges.issue(bob, me, rome, wonBy(bob, me, rome));
        jdbc.sql("update challenge set expires_at = ? where id = ?")
                .params(Instant.now().minusSeconds(1).atOffset(ZoneOffset.UTC), rematch.id()).update();

        assertThat(screen(me, "shell").path("incomingRematch").isNull()).isTrue();
    }

    @Test
    void theBadgeCountsReceivedChallengesAndWaitingChallengeRoomsButNoSharedRoom() throws Exception {
        PlayerIdentifier me = player();
        challenges.issue(player(), me, topic("Rome"), null);
        challenges.issue(player(), me, topic("Jazz"), null);
        challenges.accept(challenges.issue(player(), me, topic("Rugby"), null), me);
        challenges.issue(me, player(), topic("Opéra"), null);
        rooms.share(me, topic("Mers"));

        JsonNode shell = screen(me, "shell");

        assertThat(shell.path("challengesBadge").asInt()).isEqualTo(3);
        assertThat(shell.path("incomingRematch").isNull()).isTrue();
        assertThat(shell.path("activeGames")).isEmpty();
    }

    @Test
    void theGamesInProgressAreListedMostRecentFirstUnderTheTopicTheyKeep() throws Exception {
        PlayerIdentifier me = player();
        String pseudonym = unique("Ada");
        PlayerIdentifier ada = player(pseudonym);
        TopicIdentifier rome = topic("Rome");
        TopicIdentifier jazz = topic("Jazz");
        GameIdentifier older = games.create(played(rome), GameFixtures.opponents(ada, me), GameFixtures.questions());
        GameIdentifier newer = games.create(played(jazz), GameFixtures.opponents(me, player()), GameFixtures.questions());
        wonBy(me, player(), rome);
        jdbc.sql("update topic_names set name = 'Autre' where topic_id = ?").param(rome.id()).update();

        JsonNode active = screen(me, "shell").path("activeGames");

        assertThat(active).extracting(it -> it.path("gameId").asString())
                .containsExactly(newer.id().toString(), older.id().toString());
        assertThat(active.path(1).path("topic").path("name").asString()).isEqualTo("Rome");
        assertThat(active.path(1).path("opponent").path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(active.path(1).path("createdAt").asString()).isNotEmpty();
    }

    @Test
    void aTrainingHasNoOpponent() throws Exception {
        PlayerIdentifier me = player();
        TopicIdentifier rome = topic("Rome");
        games.create(played(rome), new com.joutio.game.valueobject.Opponents(me,
                new PlayerIdentifier(com.joutio.identity.identifier.AccountIdentifier.SYSTEM.id()), 200, 200,
                com.joutio.game.valueobject.BotDifficulty.EASY), GameFixtures.questions());

        JsonNode active = screen(me, "shell").path("activeGames");

        assertThat(active).hasSize(1);
        assertThat(active.path(0).path("opponent").isNull()).isTrue();
    }

    @Test
    void aRowWithoutItsPlayerIsRemoved() throws Exception {
        PlayerIdentifier me = player();
        PlayerIdentifier gone = player();
        TopicIdentifier rome = topic("Rome");
        games.create(played(rome), GameFixtures.opponents(me, gone), GameFixtures.questions());
        challenges.issue(gone, me, rome, wonBy(gone, me, rome));
        jdbc.sql("delete from player where id = ?").param(gone.id()).update();

        JsonNode shell = screen(me, "shell");

        assertThat(shell.path("activeGames")).isEmpty();
        assertThat(shell.path("incomingRematch").isNull()).isTrue();
    }

    @Test
    void theModerationBadgeCountsWhatWaitsInTheManagedTopics() throws Exception {
        PlayerIdentifier me = player();
        TopicIdentifier rome = draft(workshop, me, unique("Rome"));
        for (String text : new String[] {"Une ?", "Deux ?"}) {
            questions.create(rome, me, Map.of(Language.FR, new Wording(text, "a", "b", "c", "d", null)), Choice.A, null);
        }

        assertThat(screen(me, "shell").path("moderationBadge").asInt()).isEqualTo(2);
        assertThat(screen(player(), "shell").path("moderationBadge").asInt()).isZero();
    }

    @Test
    void theShellCountsTheUnreadNotifications() throws Exception {
        PlayerIdentifier me = player();
        follows.follow(player(), me);
        settled();

        assertThat(screen(me, "shell").path("unreadNotifications").asInt()).isEqualTo(1);
    }
}
