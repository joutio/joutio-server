package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.service.MatchmakingService;
import com.joutio.matchmaking.service.QuickMatchService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.UUID;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class SearchesScreenTests extends PlayersScreenTestSupport {

    @Autowired MatchmakingService matchmakings;
    @Autowired QuickMatchService quickMatches;

    @BeforeEach
    void nobodySearches() {
        jdbc.sql("update matchmaking set status = 'CANCELLED' where status = 'SEARCHING'").update();
        jdbc.sql("update quick_match set ended_at = now() where ended_at is null").update();
    }

    @Test
    void aSearchShowsItsPlayerItsTopicAndWhatAWinWouldBring() throws Exception {
        PlayerIdentifier me = player();
        PlayerIdentifier bob = player();
        duels(bob, 200, 200, 5, 3, 1, 1, 0, 0);
        MatchmakingIdentifier search = searching(bob, playable("Rome"));

        JsonNode item = screen(me, "searches").path("searches").path(0);

        assertThat(item.path("matchmakingId").asString()).isEqualTo(search.id().toString());
        assertThat(item.path("seeker").path("player").path("player").path("playerId").asString()).isEqualTo(bob.id().toString());
        assertThat(item.path("topic").path("name").asString()).isEqualTo("Rome");
        assertThat(item.path("seeker").path("wins").asInt()).isEqualTo(3);
        assertThat(item.path("seeker").path("duels").asInt()).isEqualTo(5);
        assertThat(item.path("seeker").path("ratingToWin").asInt()).isEqualTo(10);
        assertThat(item.path("seeker").path("title").isNull()).isTrue();
        assertThat(item.path("deadlineAt").asString()).isNotEmpty();
    }

    @Test
    void aRandomSearchShowsNoTopic() throws Exception {
        playable("Rome");
        MatchmakingIdentifier search = searching(player(), null);

        JsonNode item = screen(player(), "searches").path("searches").path(0);

        assertThat(item.path("matchmakingId").asString()).isEqualTo(search.id().toString());
        assertThat(item.path("topic").isNull()).isTrue();
    }

    @Test
    void theShellCountsThoseWhoWaitAndTellsWhetherOneIsReady() throws Exception {
        PlayerIdentifier me = player();
        JsonNode idle = screen(me, "shell");
        assertThat(idle.path("waitingPlayers").asInt()).isZero();
        assertThat(idle.path("quickMatch").path("quickMatchId").isNull()).isTrue();
        assertThat(idle.path("quickMatch").path("card").path("player").path("player").path("playerId").asString()).isEqualTo(me.id().toString());
        searching(player(), playable("Rome"));
        QuickMatchIdentifier mine = quickMatches.open(me, playable("Sparte"));
        JsonNode shell = screen(me, "shell");
        assertThat(shell.path("waitingPlayers").asInt()).isEqualTo(2);
        assertThat(shell.path("quickMatch").path("availability").asString()).isEqualTo("PRESENT");
        assertThat(shell.path("quickMatch").path("quickMatchId").asString()).isEqualTo(mine.id().toString());
        assertThat(shell.path("quickMatch").path("topic").path("name").asString()).isEqualTo("Sparte");
        assertThat(screen(player(), "searches").path("searches").path(0).path("matchmakingId").asString()).isNotEmpty();
    }

    @Test
    void aQuickMatchIsShownUntilItIsJoined() throws Exception {
        PlayerIdentifier me = player();
        PlayerIdentifier bob = player();
        QuickMatchIdentifier quickMatch = quickMatches.open(bob, playable("Rome"));

        JsonNode item = screen(me, "searches").path("quickMatches").path(0);
        assertThat(item.path("quickMatchId").asString()).isEqualTo(quickMatch.id().toString());
        assertThat(item.path("topic").path("name").asString()).isEqualTo("Rome");
        assertThat(item.path("seeker").path("player").path("player").path("playerId").asString()).isEqualTo(bob.id().toString());
        assertThat(screen(bob, "quick-matches/" + quickMatch.id()).path("roomId").isNull()).isTrue();

        var room = quickMatches.join(quickMatch, me);
        JsonNode joined = screen(bob, "quick-matches/" + quickMatch.id());
        assertThat(joined.path("roomId").asString()).isEqualTo(room.id().toString());
        assertThat(joined.path("opponent").path("player").path("playerId").asString()).isEqualTo(me.id().toString());
        assertThat(screen(me, "searches").path("quickMatches")).isEmpty();
    }

    private MatchmakingIdentifier searching(PlayerIdentifier player, @Nullable TopicIdentifier topic) {
        MatchmakingIdentifier search = matchmakings.create(player, topic);
        matchmakings.start(search, player);
        return search;
    }

    private TopicIdentifier playable(String name) {
        TopicIdentifier topic = topic(name);
        IntStream.range(0, 7).forEach(it -> {
            UUID question = UUID.randomUUID();
            jdbc.sql("insert into question (id, topic, creator, correct, status, answers, correct_answers, open_reports, search_text, translated, created_at, updated_at, updated_by, version) values (?, ?, ?, 'A', 'APPROVED', 0, 0, 0, 'q', false, now(), now(), ?, 0)").params(question, topic.id(), topic.id(), topic.id()).update();
            jdbc.sql("insert into question_wordings (question_id, language, text, a, b, c, d) values (?, 'FR', 'Q', 'a', 'b', 'c', 'd')").param(question).update();
        });
        return topic;
    }
}
