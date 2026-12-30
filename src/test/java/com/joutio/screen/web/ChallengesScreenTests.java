package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.service.ChallengeService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class ChallengesScreenTests extends PlayersScreenTestSupport {

    @Autowired ChallengeService challenges;
    @Autowired RoomService rooms;

    @Test
    void eachLineShowsTheOtherPlayerAndTheTopicWithBothSidesCounted() throws Exception {
        PlayerIdentifier me = player();
        String pseudonym = unique("Ada");
        PlayerIdentifier ada = player(pseudonym);
        accounts.grantPremium(new AccountIdentifier(ada.id()), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        PlayerIdentifier bob = player();
        ChallengeIdentifier received = challenges.issue(ada, me, topic("Rome"), null);
        challenges.issue(me, bob, topic("Jazz"), null);

        JsonNode screen = screen(me, "challenges");

        JsonNode line = screen.path("received").path("content").path(0);
        assertThat(line.path("challengeId").asString()).isEqualTo(received.id().toString());
        assertThat(line.path("opponent").path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(line.path("opponent").path("premium").asBoolean()).isTrue();
        assertThat(line.path("topic").path("name").asString()).isEqualTo("Rome");
        assertThat(line.path("rematch").asBoolean()).isFalse();
        assertThat(screen.path("sent").path(0).path("opponent").path("playerId").asString()).isEqualTo(bob.id().toString());
        assertThat(screen.path("counts").path("received").asInt()).isEqualTo(1);
        assertThat(screen.path("counts").path("sent").asInt()).isEqualTo(1);
        assertThat(screen.path("counts").path("rooms").asInt()).isZero();
    }

    @Test
    void onlyTheIssuerSeesWhenToRemind() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        challenges.issue(ada, bob, topic("Rome"), null);

        assertThat(screen(ada, "challenges").path("sent").path(0).path("remindableAt").asString()).isNotEmpty();
        assertThat(screen(bob, "challenges").path("received").path("content").path(0).path("remindableAt").isNull()).isTrue();
    }

    @Test
    void aRowWithoutItsPlayerIsRemoved() throws Exception {
        PlayerIdentifier me = player();
        PlayerIdentifier ada = player();
        PlayerIdentifier gone = player();
        challenges.issue(ada, me, topic("Rome"), null);
        challenges.issue(gone, me, topic("Jazz"), null);
        TopicIdentifier deleted = topic("Rugby");
        challenges.issue(player(), me, deleted, null);
        jdbc.sql("delete from player where id = ?").param(gone.id()).update();
        jdbc.sql("delete from topic_names where topic_id = ?").param(deleted.id()).update();
        jdbc.sql("delete from topic where id = ?").param(deleted.id()).update();

        JsonNode screen = screen(me, "challenges");

        assertThat(screen.path("received").path("content")).extracting(it -> it.path("topic").path("name").asString()).containsExactly("Rome");
        assertThat(screen.path("counts").path("received").asInt()).isEqualTo(3);
    }

    @Test
    void theReceivedOnesArePagedSoonestToExpireFirst() throws Exception {
        PlayerIdentifier me = player();
        challenges.issue(player(), me, topic("Rome"), null);
        challenges.issue(player(), me, topic("Jazz"), null);

        JsonNode received = screen(me, "challenges?size=1").path("received");

        assertThat(received.path("totalElements").asInt()).isEqualTo(2);
        assertThat(received.path("content")).extracting(it -> it.path("topic").path("name").asString()).containsExactly("Rome");
        assertThat(screen(me, "challenges?size=1&page=1").path("received").path("content")).extracting(it -> it.path("topic").path("name").asString())
                .containsExactly("Jazz");
    }

    @Test
    void theReceivedOnesCanBeSortedNewestFirst() throws Exception {
        PlayerIdentifier me = player();
        challenges.issue(player(), me, topic("Rome"), null);
        challenges.issue(player(), me, topic("Jazz"), null);

        assertThat(screen(me, "challenges?sort=RECENT").path("received").path("content")).extracting(it -> it.path("topic").path("name").asString())
                .containsExactly("Jazz", "Rome");
    }

    @Test
    void anAcceptedChallengeFollowsItsRoomFromBothSides() throws Exception {
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic("Rome"), null);
        challenges.accept(challenge, bob);

        JsonNode mine = screen(ada, "challenges");
        JsonNode theirs = screen(bob, "challenges");

        assertThat(mine.path("sent")).isEmpty();
        assertThat(theirs.path("received").path("content")).isEmpty();
        for (JsonNode screen : new JsonNode[] {mine, theirs}) {
            JsonNode accepted = screen.path("accepted").path(0);
            assertThat(accepted.path("status").asString()).isEqualTo("ROOM_OPENED");
            assertThat(accepted.path("roomId").asString()).isEqualTo(screen.path("challengeRooms").path(0).path("roomId").asString()).isNotEmpty();
            assertThat(screen.path("challengeRooms").path(0).path("origin").asString()).isEqualTo("CHALLENGE");
            assertThat(screen.path("counts").path("rooms").asInt()).isEqualTo(1);
        }
        assertThat(mine.path("accepted").path(0).path("sent").asBoolean()).isTrue();
        assertThat(theirs.path("accepted").path(0).path("sent").asBoolean()).isFalse();
        assertThat(theirs.path("challengeRooms").path(0).path("opponent").path("playerId").asString()).isEqualTo(ada.id().toString());
    }

    @Test
    void aSharedRoomNobodyJoinedHasNoOpponentAndATrainingRoomIsNotListed() throws Exception {
        PlayerIdentifier ada = player();
        rooms.share(ada, topic("Rome"));
        rooms.train(ada, topic("Jazz"), BotDifficulty.EASY);

        JsonNode screen = screen(ada, "challenges");

        assertThat(screen.path("challengeRooms")).isEmpty();
        assertThat(screen.path("sharedRooms")).hasSize(1);
        assertThat(screen.path("sharedRooms").path(0).path("opponent").isNull()).isTrue();
        assertThat(screen.path("sharedRooms").path(0).path("topic").path("name").asString()).isEqualTo("Rome");
        assertThat(screen.path("counts").path("rooms").asInt()).isEqualTo(1);
    }
}
