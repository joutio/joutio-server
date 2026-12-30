package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.GameFixtures;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.topic.identifier.TopicIdentifier;
import java.io.UnsupportedEncodingException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Le casier par HTTP : porter et ôter, l'écran Avatar, et ce que les écrans d'un duel en montrent. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AvatarScreensTests {

    @Autowired MockMvcTester mvc;
    @Autowired JsonMapper json;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired GameService games;
    @Autowired JdbcClient jdbc;

    PlayerIdentifier ada;
    PlayerIdentifier bob;
    TopicIdentifier topic;

    @BeforeEach
    void playersAndTopic() {
        ada = player();
        bob = player();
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

    MvcTestResult put(PlayerIdentifier me, String what, String body) {
        return mvc.put().uri("/api/me/locker/" + what).contentType(MediaType.APPLICATION_JSON).content(body)
                .with(jwt().jwt(it -> it.subject(me.id().toString()))).exchange();
    }

    MvcTestResult delete(PlayerIdentifier me, String what) {
        return mvc.delete().uri("/api/me/locker/" + what).with(jwt().jwt(it -> it.subject(me.id().toString()))).exchange();
    }

    JsonNode shown(PlayerIdentifier me, String screen) throws UnsupportedEncodingException {
        MvcTestResult result = mvc.get().uri("/api/screens/" + screen).with(jwt().jwt(it -> it.subject(me.id().toString()))).exchange();
        assertThat(result).hasStatusOk();
        return json.readTree(result.getResponse().getContentAsString());
    }

    void refused(MvcTestResult result, HttpStatus status, String code) {
        assertThat(result).hasStatus(status).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:" + code);
    }

    /** Sept jours d'affilée jusqu'à aujourd'hui : le badge d'assiduité bronze et son article. */
    void assiduous(PlayerIdentifier player) {
        UUID progress = UUID.randomUUID();
        jdbc.sql("insert into player_progress (id, player, rating, peak_rating, rated_games, wins, draws, losses, win_streak, best_win_streak, best_score, perfect_duels, fast_answers, illustrated_answers, day_streak, best_day_streak, last_active_day, version) values (?, ?, 200, 200, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 9, 9, ?, 0)")
                .params(progress, player.id(), LocalDate.now(ZoneId.of("Europe/Paris"))).update();
        jdbc.sql("insert into player_progress_badges (player_progress_id, badge, tier, earned_at) values (?, 'ASSIDUITY', 'BRONZE', now())").param(progress).update();
        UUID possession = UUID.randomUUID();
        jdbc.sql("insert into possession (id, player, article, version) values (?, ?, 'MICAH_AVATAR', 0)").params(possession, player.id()).update();
        jdbc.sql("insert into possession_origins (possession_id, origin, acquired_at) values (?, 'BADGE', now())").param(possession).update();
    }

    void reached(PlayerIdentifier player, String tier) {
        UUID progress = UUID.randomUUID();
        jdbc.sql("insert into topic_progress (id, player, topic, xp, games, version) values (?, ?, ?, 600, 1, 0)").params(progress, player.id(), topic.id()).update();
        jdbc.sql("insert into topic_progress_titles (topic_progress_id, tier, unlocked_at) values (?, ?, now())").params(progress, tier).update();
    }

    @Test
    void anEmptyLockerShowsEveryStyleAndTheArticlesToUnlock() throws Exception {
        JsonNode screen = shown(ada, "avatar");
        JsonNode locker = screen.path("locker");
        assertThat(locker.path("playerId").asString()).isEqualTo(ada.id().toString());
        assertThat(locker.path("avatar").isNull()).isTrue();
        assertThat(locker.path("title").isNull()).isTrue();
        assertThat(locker.path("premium").asBoolean()).isFalse();
        assertThat(locker.path("version").asLong()).isEqualTo(-1);
        assertThat(locker.path("styles")).extracting(it -> it.path("style").asString() + " " + it.path("state").asString())
                .containsExactly("BASE AVAILABLE", "MICAH REWARD_LOCKED", "LORELEI PREMIUM_LOCKED", "NOTIONISTS PREMIUM_LOCKED");
        JsonNode article = screen.path("articles").path(0);
        assertThat(article.path("code").asString()).isEqualTo("MICAH_AVATAR");
        assertThat(article.path("type").asString()).isEqualTo("AVATAR_STYLE");
        assertThat(article.path("avatarStyle").asString()).isEqualTo("MICAH");
        assertThat(article.path("acquisitions")).isEmpty();
        assertThat(article.path("condition").path("code").asString()).isEqualTo("ASSIDUITY");
        assertThat(article.path("condition").path("type").asString()).isEqualTo("LADDER");
        assertThat(article.path("condition").path("family").asString()).isEqualTo("ASSIDUITY");
        assertThat(article.path("condition").path("metric").asString()).isEqualTo("DAILY_STREAK");
        assertThat(article.path("condition").path("tier").asString()).isEqualTo("BRONZE");
        assertThat(article.path("condition").path("target").asInt()).isEqualTo(7);
        assertThat(article.path("condition").path("progress").asInt()).isZero();
        assertThat(article.path("usable").asBoolean()).isFalse();
    }

    @Test
    void anOwnedStyleIsWornAndShownInTheCollection() throws Exception {
        assiduous(ada);
        assertThat(put(ada, "avatar", "{\"style\":\"MICAH\",\"traits\":{\"hair\":\"pixie\"}}")).hasStatus(HttpStatus.NO_CONTENT);

        JsonNode screen = shown(ada, "avatar");
        assertThat(screen.path("locker").path("avatar").path("style").asString()).isEqualTo("MICAH");
        assertThat(screen.path("locker").path("avatar").path("traits").path("hair").asString()).isEqualTo("pixie");
        JsonNode article = shown(ada, "profile/collection").path("articles").path(0);
        assertThat(article).isEqualTo(screen.path("articles").path(0));
        assertThat(article.path("condition").path("progress").asInt()).isEqualTo(7);
        assertThat(article.path("acquisitions").path(0).path("origin").asString()).isEqualTo("BADGE");
        assertThat(article.path("acquisitions").path(0).path("acquiredAt").isNull()).isFalse();
        assertThat(article.path("usable").asBoolean()).isTrue();
    }

    @Test
    void premiumLendsAnArticleWithoutGivingIt() throws Exception {
        accounts.grantPremium(new AccountIdentifier(ada.id()), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        JsonNode article = shown(ada, "profile/collection").path("articles").path(0);
        assertThat(article.path("usable").asBoolean()).isTrue();
        assertThat(article.path("acquisitions")).isEmpty();
    }

    @Test
    void wearingAndTakingOffAnswerNoContent() throws Exception {
        assertThat(put(ada, "avatar", "{\"style\":\"BASE\"}")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(shown(ada, "avatar").path("locker").path("avatar").path("traits")).isEmpty();
        reached(ada, "BRONZE");
        assertThat(put(ada, "title", "{\"topicId\":\"" + topic.id() + "\",\"tier\":\"BRONZE\"}")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(shown(ada, "avatar").path("locker").path("title").path("tier").asString()).isEqualTo("BRONZE");

        assertThat(delete(ada, "avatar")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete(ada, "title")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(delete(ada, "title")).hasStatus(HttpStatus.NO_CONTENT);
        JsonNode locker = shown(ada, "avatar").path("locker");
        assertThat(locker.path("avatar").isNull()).isTrue();
        assertThat(locker.path("title").isNull()).isTrue();
    }

    @Test
    void aRefusedChoiceKeepsItsType() {
        refused(put(ada, "avatar", "{\"style\":\"MICAH\"}"), HttpStatus.FORBIDDEN, "authorization:articleLocked");
        refused(put(ada, "avatar", "{\"style\":\"LORELEI\"}"), HttpStatus.FORBIDDEN, "authorization:premiumRequired");
        refused(put(ada, "avatar", "{\"style\":\"BASE\",\"traits\":{\"Hair\":\"a\"}}"), HttpStatus.BAD_REQUEST, "profile:avatarTraitsInvalid");
        refused(put(ada, "title", "{\"topicId\":\"" + topic.id() + "\",\"tier\":\"FER\"}"), HttpStatus.BAD_REQUEST, "profile:titleNotEarned");
        assertThat(put(ada, "avatar", "{\"style\":\"PIXEL\"}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(ada, "avatar", "{}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(ada, "title", "{\"topicId\":\"pas-un-uuid\",\"tier\":\"FER\"}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(ada, "title", "{\"topicId\":\"" + topic.id() + "\",\"tier\":\"BOIS\"}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(ada, "title", "{\"topicId\":\"" + topic.id() + "\",\"tier\":\"\"}")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theDuelScreensShowWhatEachPlayerWears() throws Exception {
        accounts.grantPremium(new AccountIdentifier(bob.id()), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        assertThat(put(ada, "avatar", "{\"style\":\"BASE\",\"traits\":{\"hair\":\"full\"}}")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(put(bob, "avatar", "{\"style\":\"NOTIONISTS\"}")).hasStatus(HttpStatus.NO_CONTENT);
        reached(ada, "BRONZE");
        assertThat(put(ada, "title", "{\"topicId\":\"" + topic.id() + "\",\"tier\":\"BRONZE\"}")).hasStatus(HttpStatus.NO_CONTENT);
        GameIdentifier game = games.create(GameFixtures.played(topic), GameFixtures.opponents(ada, bob), GameFixtures.questions());

        JsonNode screen = shown(bob, "games/" + game.id());
        assertThat(screen.path("me").path("player").path("avatar").path("style").asString()).isEqualTo("NOTIONISTS");
        assertThat(screen.path("opponent").path("player").path("avatar").path("traits").path("hair").asString()).isEqualTo("full");
        assertThat(screen.path("myTitle").isNull()).isTrue();
        assertThat(screen.path("opponentTitle").path("tier").asString()).isEqualTo("BRONZE");
        assertThat(screen.path("opponentTitle").path("topicId").asString()).isEqualTo(topic.id().toString());
        assertThat(screen.path("opponentTitle").path("topic").path("name").asString()).isEqualTo("Histoire");
        assertThat(shown(ada, "games/" + game.id()).path("myTitle").path("tier").asString()).isEqualTo("BRONZE");
    }
}
