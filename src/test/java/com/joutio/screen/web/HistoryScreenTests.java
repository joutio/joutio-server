package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class HistoryScreenTests extends PlayersScreenTestSupport {

    private static java.util.List<String> ids(JsonNode history) {
        return history.path("matches").path("content").valueStream().map(it -> it.path("gameId").asString()).toList();
    }

    private static String[] of(GameIdentifier... games) {
        return java.util.Arrays.stream(games).map(game -> game.id().toString()).toArray(String[]::new);
    }

    private void score(GameIdentifier game, int first, int second) {
        jdbc.sql("update game set first_score = ?, second_score = ? where id = ?").params(first, second, game.id()).update();
    }

    @Test
    void theMostRecentComeFirstAndNothingIsNamedWithoutFilter() throws Exception {
        PlayerIdentifier ada = player();
        TopicIdentifier rome = topic("Rome");
        GameIdentifier first = wonBy(ada, player(), rome);
        GameIdentifier second = trained(ada, rome);

        JsonNode history = screen(ada, "history");

        assertThat(ids(history)).containsExactly(of(second, first));
        assertThat(history.path("opponent").isNull()).isTrue();
        assertThat(history.path("topic").isNull()).isTrue();
        assertThat(ids(screen(ada, "history?sort=OLDEST"))).containsExactly(of(first, second));
    }

    @Test
    void theBestScoresOfThePlayerComeFirstWhateverTheirSeat() throws Exception {
        PlayerIdentifier ada = player();
        TopicIdentifier rome = topic("Rome");
        GameIdentifier low = wonBy(ada, player(), rome);
        GameIdentifier high = wonBy(player(), ada, rome);
        GameIdentifier middle = wonBy(ada, player(), rome);
        settled();
        score(low, 10, 90);
        score(high, 0, 80);
        score(middle, 40, 0);

        assertThat(ids(screen(ada, "history?sort=SCORE"))).containsExactly(of(high, middle, low));
        assertThat(ids(screen(ada, "history?sort=SCORE&size=1&page=1"))).containsExactly(of(middle));
    }

    @Test
    void theSearchReadsThePlayedTopicAndTheOpponentWithoutAccents() throws Exception {
        PlayerIdentifier ada = player();
        String pseudonym = unique("Bob");
        PlayerIdentifier bob = player(pseudonym);
        TopicIdentifier greece = topic("Grèce antique");
        TopicIdentifier jazz = topic("Jazz");
        GameIdentifier greek = wonBy(ada, bob, greece);
        GameIdentifier music = wonBy(bob, ada, jazz);
        GameIdentifier other = wonBy(ada, player(), jazz);
        GameIdentifier training = trained(ada, greece);

        assertThat(ids(screen(ada, "history?q=ANTIQUE grece"))).containsExactly(of(training, greek));
        assertThat(ids(screen(ada, "history?q=" + pseudonym.toLowerCase()))).containsExactly(of(music, greek));
        assertThat(ids(screen(ada, "history?q=jazz " + pseudonym))).containsExactly(of(music));
        assertThat(ids(screen(ada, "history?q=jazz&outcome=WIN"))).containsExactly(of(other));
        assertThat(ids(screen(ada, "history?q=jazz&sort=SCORE"))).containsExactlyInAnyOrder(of(music, other));
        assertThat(ids(screen(ada, "history?q= "))).hasSize(4);
        assertThat(ids(screen(ada, "history?q=nowhere"))).isEmpty();
    }

    @Test
    void theFiltersKeepTheMatchingGamesAndTheHeaderNamesThem() throws Exception {
        PlayerIdentifier ada = player();
        String pseudonym = unique("Bob");
        PlayerIdentifier bob = player(pseudonym);
        TopicIdentifier rome = topic("Rome");
        TopicIdentifier jazz = topic("Jazz");
        GameIdentifier won = wonBy(ada, bob, rome);
        GameIdentifier lost = wonBy(bob, ada, jazz);
        GameIdentifier training = trained(ada, rome);

        assertThat(ids(screen(ada, "history?outcome=WIN"))).containsExactly(of(won));
        assertThat(ids(screen(ada, "history?opponentType=BOT"))).containsExactly(of(training));
        assertThat(ids(screen(ada, "history?opponentType=HUMAN"))).containsExactly(of(lost, won));
        JsonNode filtered = screen(ada, "history?opponentId={opponent}&topicId={topic}", bob.id(), jazz.id());
        assertThat(ids(filtered)).containsExactly(of(lost));
        assertThat(filtered.path("opponent").path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(filtered.path("topic").path("name").asString()).isEqualTo("Jazz");
    }

    @Test
    void aDeletedTopicKeepsTheNameItWasPlayedUnder() throws Exception {
        PlayerIdentifier ada = player();
        TopicIdentifier rome = topic("Rome");
        wonBy(ada, player(), rome);
        jdbc.sql("delete from topic_names where topic_id = ?").param(rome.id()).update();
        jdbc.sql("delete from topic where id = ?").param(rome.id()).update();

        JsonNode history = screen(ada, "history?topicId={topic}&outcome=LOSS", rome.id());

        assertThat(ids(history)).isEmpty();
        assertThat(history.path("topic").path("name").asString()).isEqualTo("Rome");
    }
}
