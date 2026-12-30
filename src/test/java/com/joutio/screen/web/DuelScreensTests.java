package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.GameFixtures;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.topic.service.TopicService;
import org.springframework.transaction.support.TransactionTemplate;
import com.joutio.game.valueobject.RoundStatus;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.MatchmakingService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.Choice;
import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Les écrans du salon, de la recherche, du duel et de son résultat, lus par HTTP. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class DuelScreensTests {

    @Autowired MockMvcTester mvc;
    @Autowired JsonMapper json;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired RoomService rooms;
    @Autowired MatchmakingService matchmakings;
    @Autowired GameService games;
    @Autowired TopicService topics;
    @Autowired LockerService lockers;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient jdbc;

    PlayerIdentifier ada;
    PlayerIdentifier bob;
    PlayerIdentifier eve;
    TopicIdentifier topic;

    @BeforeEach
    void playersAndTopic() {
        ada = player();
        bob = player();
        eve = player();
        topic = new TopicIdentifier(UUID.randomUUID());
        jdbc.sql("insert into topic (id, creator, category, search_text, official, closed, updated_by, status, plays, created_at, updated_at, version) values (?, ?, 'HISTORY', '', false, false, gen_random_uuid(), 'PUBLISHED', 0, now(), now(), 0)")
                .params(topic.id(), topic.id()).update();
        jdbc.sql("insert into topic_names (topic_id, language, name) values (?, 'FR', 'Histoire')").param(topic.id()).update();
    }

    PlayerIdentifier player() {
        AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
        accounts.register(id, new Email(id.id() + "@joutio.test"), null);
        PlayerIdentifier player = new PlayerIdentifier(id.id());
        await().until(() -> players.find(player).isPresent());
        return player;
    }

    MvcTestResult read(PlayerIdentifier me, String screen, Object id) {
        return mvc.get().uri("/api/screens/" + screen + "/{id}", id).with(jwt().jwt(it -> it.subject(me.id().toString()))).exchange();
    }

    JsonNode shown(PlayerIdentifier me, String screen, Object id) throws UnsupportedEncodingException {
        MvcTestResult result = read(me, screen, id);
        assertThat(result).hasStatusOk();
        return json.readTree(result.getResponse().getContentAsString());
    }

    void refused(MvcTestResult result, String code) {
        assertThat(result).hasStatus(HttpStatus.NOT_FOUND).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:" + code);
    }

    GameIdentifier duel() {
        PlayedTopic played = transactions.execute(status -> PlayedTopic.of(topics.find(topic).orElseThrow()));
        return games.create(played, GameFixtures.opponents(ada, bob), GameFixtures.questions());
    }

    /** Les deux joueurs se disent prêts, puis la manche 1 avance jusqu'à l'état attendu. */
    void awaitFirstRound(GameIdentifier game, RoundStatus status) {
        games.ready(game, ada);
        games.ready(game, bob);
        await().atMost(Duration.ofSeconds(12)).until(() -> games.find(game).orElseThrow().getRounds().getFirst().getStatus() == status);
    }

    private MatchmakingIdentifier searching(PlayerIdentifier player) {
        MatchmakingIdentifier search = matchmakings.create(player, topic);
        matchmakings.start(search, player);
        return search;
    }

    @Test
    void anyPlayerReadsARoom() throws Exception {
        RoomIdentifier room = rooms.share(ada, topic);
        JsonNode screen = shown(eve, "rooms", room.id());
        assertThat(screen.path("roomId").asString()).isEqualTo(room.id().toString());
        assertThat(screen.path("topic").path("name").asString()).isEqualTo("Histoire");
        assertThat(screen.path("players")).hasSize(1);
        assertThat(screen.path("players").path(0).path("player").path("playerId").asString()).isEqualTo(ada.id().toString());
        assertThat(screen.path("players").path(0).path("rating").asInt()).isEqualTo(200);
        assertThat(screen.path("state").path("places").path(0).path("role").asString()).isEqualTo("INITIATOR");
        assertThat(screen.path("state").path("gameId").isNull()).isTrue();
    }

    @Test
    void theBotIsSeatedWithoutRatingNorCountry() throws Exception {
        RoomIdentifier room = rooms.train(ada, topic, BotDifficulty.HARD);
        JsonNode screen = shown(ada, "rooms", room.id());
        assertThat(screen.path("botDifficulty").asString()).isEqualTo("HARD");
        assertThat(screen.path("players")).hasSize(2);
        JsonNode bot = screen.path("players").path(1);
        assertThat(bot.path("player").path("pseudonym").asString()).isEqualTo("JoutioBot");
        assertThat(bot.path("rating").isNull()).isTrue();
        assertThat(bot.path("country").isNull()).isTrue();
        assertThat(screen.path("state").path("places").path(1).path("present").asBoolean()).isTrue();
    }

    @Test
    void anErasedRoomIsNotFound() {
        RoomIdentifier room = rooms.share(ada, topic);
        jdbc.sql("delete from room_topic_names where room_id = ?").param(room.id()).update();
        jdbc.sql("delete from room where id = ?").param(room.id()).update();
        refused(read(ada, "rooms", room.id()), "room:notFound");
    }

    @Test
    void aSearchIsOnlyReadByItsPlayer() throws Exception {
        MatchmakingIdentifier search = searching(ada);
        JsonNode screen = shown(ada, "matchmakings", search.id());
        assertThat(screen.path("matchmakingId").asString()).isEqualTo(search.id().toString());
        assertThat(screen.path("opponent").isNull()).isTrue();
        assertThat(screen.path("state").path("status").asString()).isEqualTo("SEARCHING");
        refused(read(bob, "matchmakings", search.id()), "matchmaking:notFound");
        refused(read(ada, "matchmakings", UUID.randomUUID()), "matchmaking:notFound");
    }

    @Test
    void aGameIsOnlyReadByItsPlayers() throws Exception {
        GameIdentifier game = games.create(GameFixtures.played(topic), GameFixtures.opponents(ada, bob), GameFixtures.illustratedQuestions());
        JsonNode screen = shown(bob, "games", game.id());
        assertThat(screen.path("me").path("player").path("playerId").asString()).isEqualTo(bob.id().toString());
        assertThat(screen.path("opponent").path("player").path("playerId").asString()).isEqualTo(ada.id().toString());
        assertThat(screen.path("questionImageUrls")).extracting(JsonNode::asString).containsExactly("image-1.webp", "image-2.webp");
        assertThat(screen.path("state").path("gameId").asString()).isEqualTo(game.id().toString());
        refused(read(eve, "games", game.id()), "game:notFound");
        refused(read(ada, "games", UUID.randomUUID()), "game:notFound");
        refused(result(eve, game), "game:notFound");
        refused(result(ada, UUID.randomUUID()), "game:notFound");
    }

    MvcTestResult result(PlayerIdentifier me, Object game) {
        Object id = game instanceof GameIdentifier identifier ? identifier.id() : game;
        return mvc.get().uri("/api/screens/games/{id}/result", id).with(jwt().jwt(it -> it.subject(me.id().toString()))).exchange();
    }

    JsonNode shownResult(PlayerIdentifier me, GameIdentifier game) throws UnsupportedEncodingException {
        MvcTestResult answer = result(me, game);
        assertThat(answer).hasStatusOk();
        return json.readTree(answer.getResponse().getContentAsString());
    }

    @Test
    void theResultIsCompletedOnceTheDuelIsCounted() throws Exception {
        jdbc.sql("insert into topic_titles (topic_id, language, tier, title) values (?, 'FR', 'FER', 'Apprenti')").param(topic.id()).update();
        GameIdentifier game = duel();
        JsonNode before = shownResult(ada, game);
        assertThat(before.path("outcome").asString()).isEqualTo("IN_PROGRESS");
        for (String part : List.of("reward", "elo", "mastery", "streaks", "streakDay")) {
            assertThat(before.path(part).isNull()).as(part).isTrue();
        }
        assertThat(before.path("badges")).isEmpty();

        games.forfeit(game, bob);
        await().until(() -> !shownResult(ada, game).path("reward").isNull());

        JsonNode counted = shownResult(ada, game);
        assertThat(counted.path("outcome").asString()).isEqualTo("WIN");
        assertThat(counted.path("forfeiterId").asString()).isEqualTo(bob.id().toString());
        assertThat(counted.path("reward").path("xp").asInt()).isEqualTo(50);
        assertThat(counted.path("reward").path("victoryBonus").asInt()).isEqualTo(50);
        JsonNode elo = counted.path("elo");
        assertThat(elo.path("rating").asInt()).isEqualTo(210);
        assertThat(elo.path("ratingChange").asInt()).isEqualTo(10);
        assertThat(elo.path("rated").asBoolean()).isTrue();
        assertThat(elo.path("peakRating").asInt()).isEqualTo(210);
        assertThat(elo.path("ratedGames").asInt()).isEqualTo(1);
        assertThat(elo.path("opponentRating").asInt()).isEqualTo(190);
        assertThat(elo.path("opponentRatingChange").asInt()).isEqualTo(-10);
        JsonNode mastery = counted.path("mastery");
        assertThat(mastery.path("xp").asInt()).isEqualTo(50);
        assertThat(mastery.path("xpGained").asInt()).isEqualTo(50);
        assertThat(mastery.path("tier").asString()).isEqualTo("FER");
        assertThat(mastery.path("nextTier").asString()).isEqualTo("BRONZE");
        assertThat(mastery.path("progressPercent").asInt()).isEqualTo(10);
        assertThat(mastery.path("remainingXp").asInt()).isEqualTo(450);
        assertThat(mastery.path("reachedTitles").path(0).path("title").asString()).isEqualTo("Apprenti");
        assertThat(counted.path("badges")).extracting(it -> it.path("code").asString() + " " + it.path("tier").asString())
                .containsExactly("FIRST_WIN BRONZE", "DUELIST FER", "MASTER FER");
        assertThat(counted.path("badges").path(1).path("next").path("tier").asString()).isEqualTo("BRONZE");
        assertThat(counted.path("badges").path(1).path("next").path("target").asInt()).isEqualTo(5);
        assertThat(counted.path("streaks").path("mine").asInt()).isEqualTo(1);
        assertThat(counted.path("streaks").path("opponent").asInt()).isEqualTo(1);
        assertThat(counted.path("streakDay").asInt()).isEqualTo(1);
    }

    @Test
    void theTallyCountsTheClosedRounds() throws Exception {
        GameIdentifier game = duel();
        awaitFirstRound(game, RoundStatus.ANSWERABLE);
        games.answer(game, ada, 1, Choice.A, null);
        games.answer(game, bob, 1, Choice.B, null);
        JsonNode screen = shownResult(ada, game);
        assertThat(screen.path("rounds")).hasSize(1);
        assertThat(screen.path("rounds").path(0).path("correctAnswer").asString()).isEqualTo("A");
        JsonNode tally = screen.path("tally");
        assertThat(tally.path("basePoints").asInt()).isEqualTo(10);
        assertThat(tally.path("speedBonus").asInt()).isEqualTo(screen.path("myScore").asInt() - 10);
        assertThat(tally.path("correctAnswers").asInt()).isEqualTo(1);
        assertThat(tally.path("fastAnswers").asInt()).isEqualTo(1);
        assertThat(tally.path("answeredRounds").asInt()).isEqualTo(1);
        assertThat(tally.path("totalRounds").asInt()).isEqualTo(7);
    }

    @Test
    void aTrainingHasNoReward() throws Exception {
        GameIdentifier game = games.create(GameFixtures.played(topic), new Opponents(ada, new PlayerIdentifier(AccountIdentifier.SYSTEM.id()), 200, 200, BotDifficulty.EASY),
                GameFixtures.questions());
        games.forfeit(game, ada);
        await().until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Integer.class).single() == 0);
        JsonNode screen = shownResult(ada, game);
        assertThat(screen.path("opponent").path("player").path("pseudonym").asString()).isEqualTo("JoutioBot");
        for (String part : List.of("reward", "elo", "mastery", "streaks", "streakDay")) {
            assertThat(screen.path(part).isNull()).as(part).isTrue();
        }
        assertThat(screen.path("badges")).isEmpty();
    }

    @Test
    void theAnswerIsHiddenUntilTheReveal() throws Exception {
        GameIdentifier game = duel();
        awaitFirstRound(game, RoundStatus.ANSWERABLE);
        assertThat(shown(ada, "games", game.id()).path("state").path("rounds").path(0).path("correctAnswer").isNull()).isTrue();
        games.answer(game, ada, 1, Choice.A, null);
        games.answer(game, bob, 1, Choice.B, null);
        assertThat(shown(ada, "games", game.id()).path("state").path("rounds").path(0).path("correctAnswer").asString()).isEqualTo("A");
    }

    @Test
    void theFaceOffShowsTheWornTitlesAsTheTopicWroteThem() throws Exception {
        jdbc.sql("insert into topic_titles (topic_id, language, tier, title) values (?, 'FR', 'FER', 'Apprenti')").param(topic.id()).update();
        UUID progress = UUID.randomUUID();
        jdbc.sql("insert into topic_progress (id, player, topic, xp, games, version) values (?, ?, ?, 10, 1, 0)")
                .params(progress, bob.id(), topic.id()).update();
        jdbc.sql("insert into topic_progress_titles (topic_progress_id, tier, unlocked_at) values (?, 'FER', now())").param(progress).update();
        lockers.wearTitle(bob, new WornTitle(topic, TitleTier.FER));
        GameIdentifier game = duel();

        JsonNode screen = shown(ada, "games", game.id());

        assertThat(screen.path("opponentTitle").path("title").asString()).isEqualTo("Apprenti");
        assertThat(screen.path("myTitle").isNull()).isTrue();
    }

    @Test
    void aMissingLanguageFallsBackToFrench() throws Exception {
        players.updateLanguage(bob, Language.EN);
        GameIdentifier game = duel();
        awaitFirstRound(game, RoundStatus.QUESTION_SHOWN);
        JsonNode screen = shown(bob, "games", game.id());
        assertThat(screen.path("topic").path("name").asString()).isEqualTo("Histoire");
        assertThat(screen.path("state").path("rounds").path(0).path("question").path("text").asString()).isEqualTo("Question 1");
    }

    /** Le créateur du sujet supprime son compte : le sujet part avec lui. */
    void deleteTopic() {
        PlayerIdentifier creator = player();
        jdbc.sql("insert into topic_member (id, topic, player, role, added_at) values (gen_random_uuid(), ?, ?, 'CREATOR', now())")
                .params(topic.id(), creator.id()).update();
        jdbc.sql("update topic set creator = ? where id = ?").params(creator.id(), topic.id()).update();
        accounts.delete(new AccountIdentifier(creator.id()));
        await().until(() -> jdbc.sql("select count(*) from topic where id = ?").param(topic.id()).query(Integer.class).single() == 0);
    }

    @Test
    void aGameKeepsWhatWasPlayedOnceItsTopicIsDeleted() throws Exception {
        jdbc.sql("update topic set banner_url = 'banner.webp', pictogram_url = 'pictogram.webp', official = true where id = ?").param(topic.id()).update();
        jdbc.sql("insert into topic_titles (topic_id, language, tier, title) values (?, 'FR', 'FER', 'Apprenti')").param(topic.id()).update();
        GameIdentifier game = duel();

        deleteTopic();
        JsonNode played = shown(ada, "games", game.id()).path("topic");
        games.forfeit(game, bob);
        await().until(() -> !shownResult(ada, game).path("reward").isNull());

        JsonNode result = shownResult(ada, game);
        assertThat(result.path("topic")).isEqualTo(played);
        assertThat(played.path("topicId").asString()).isEqualTo(topic.id().toString());
        assertThat(played.path("name").asString()).isEqualTo("Histoire");
        assertThat(played.path("category").asString()).isEqualTo("HISTORY");
        assertThat(played.path("bannerUrl").asString()).isEqualTo("banner.webp");
        assertThat(played.path("pictogramUrl").asString()).isEqualTo("pictogram.webp");
        assertThat(played.path("official").asBoolean()).isTrue();
        assertThat(result.path("mastery").path("reachedTitles").path(0).path("title").asString()).isEqualTo("Apprenti");
    }

    @Test
    void theRoomAndSearchOfADeletedTopicShowAsCancelled() throws Exception {
        RoomIdentifier room = rooms.share(ada, topic);
        MatchmakingIdentifier search = searching(bob);
        JsonNode shared = shown(ada, "rooms", room.id()).path("topic");

        deleteTopic();
        await().until(() -> shown(ada, "rooms", room.id()).path("state").path("status").asString().equals("CANCELLED")
                && shown(bob, "matchmakings", search.id()).path("state").path("status").asString().equals("CANCELLED"));

        assertThat(shown(ada, "rooms", room.id()).path("topic")).isEqualTo(shared);
        assertThat(shown(bob, "matchmakings", search.id()).path("topic")).isEqualTo(shared);
        assertThat(shared.path("name").asString()).isEqualTo("Histoire");
    }

    @Test
    void aDeletedOpponentHasNoCard() throws Exception {
        GameIdentifier game = duel();
        games.forfeit(game, bob);
        accounts.delete(new AccountIdentifier(bob.id()));
        await().until(() -> players.find(bob).isEmpty());
        assertThat(shown(ada, "games", game.id()).path("opponent").isNull()).isTrue();
        assertThat(shownResult(ada, game).path("opponent").isNull()).isTrue();
    }

    MvcTestResult presence(HttpMethod method, PlayerIdentifier me, GameIdentifier game) {
        return mvc.method(method).uri("/api/games/{id}/result/presence", game.id()).with(jwt().jwt(it -> it.subject(me.id().toString()))).exchange();
    }

    @Test
    void theResultTellsWhetherTheOpponentIsStillThere() throws Exception {
        GameIdentifier game = duel();
        games.forfeit(game, bob);
        assertThat(shownResult(ada, game).path("opponentPresent").asBoolean()).isFalse();
        assertThat(presence(HttpMethod.PUT, bob, game)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(shownResult(ada, game).path("opponentPresent").asBoolean()).isTrue();
        assertThat(shownResult(bob, game).path("opponentPresent").asBoolean()).isFalse();
        assertThat(presence(HttpMethod.DELETE, bob, game)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(shownResult(ada, game).path("opponentPresent").asBoolean()).isFalse();
        assertThat(presence(HttpMethod.PUT, eve, game)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:game:participantNotInGame");
    }
}
