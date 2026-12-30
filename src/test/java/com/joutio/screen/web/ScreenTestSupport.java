package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.player.valueobject.Pseudonym;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicFollowService;
import com.joutio.topic.valueobject.SearchText;
import java.io.UnsupportedEncodingException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Des écrans lus par HTTP, sur un catalogue vidé avant chaque test : les autres tests partagent la base. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
abstract class ScreenTestSupport {

    @Autowired MockMvcTester mvc;
    @Autowired JsonMapper json;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired TopicFollowService topicFollows;
    @Autowired JdbcClient jdbc;

    @BeforeEach
    void emptyCatalog() {
        for (String table : new String[] {"topic_play", "topic_follow", "topic_titles", "topic_names", "topic_descriptions", "topic_member", "topic"}) {
            jdbc.sql("delete from " + table).update();
        }
    }

    PlayerIdentifier player() {
        AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
        accounts.register(id, new Email(id.id() + "@joutio.test"), null);
        PlayerIdentifier player = new PlayerIdentifier(id.id());
        await().until(() -> players.find(player).isPresent());
        return player;
    }

    PlayerIdentifier player(String pseudonym) {
        PlayerIdentifier player = player();
        players.updatePseudonym(player, new Pseudonym(pseudonym));
        return player;
    }

    TopicIdentifier topic(String name) {
        return topic(name, "HISTORY", "PUBLISHED", UUID.randomUUID(), 0, Instant.now());
    }

    TopicIdentifier topic(String name, String category, String status, UUID creator, int plays, Instant freshAt) {
        TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());
        jdbc.sql("insert into topic (id, creator, category, search_text, official, closed, updated_by, status, plays, created_at, updated_at, fresh_at, version) values (?, ?, ?, '', false, false, ?, ?, ?, now(), now(), ?, 0)")
                .params(topic.id(), creator, category, creator, status, plays, freshAt.atOffset(ZoneOffset.UTC)).update();
        name(topic, "FR", name);
        return topic;
    }

    void name(TopicIdentifier topic, String language, String name) {
        jdbc.sql("update topic set search_text = concat_ws(' ', nullif(search_text, ''), ?) where id = ?").params(SearchText.of(name), topic.id()).update();
        jdbc.sql("insert into topic_names (topic_id, language, name) values (?, ?, ?)").params(topic.id(), language, name).update();
    }

    void customTitle(TopicIdentifier topic, String language, String tier, String label) {
        jdbc.sql("insert into topic_titles (topic_id, language, tier, title) values (?, ?, ?, ?)").params(topic.id(), language, tier, label).update();
    }

    void played(TopicIdentifier topic, int times, int hoursAgo) {
        for (int i = 0; i < times; i++) {
            jdbc.sql("insert into topic_play (id, topic, ended_at) values (?, ?, ?)")
                    .params(UUID.randomUUID(), topic.id(), Instant.now().minus(hoursAgo, ChronoUnit.HOURS).atOffset(ZoneOffset.UTC)).update();
        }
    }

    void topicXp(PlayerIdentifier player, TopicIdentifier topic, int xp) {
        UUID progress = UUID.randomUUID();
        jdbc.sql("insert into topic_progress (id, player, topic, xp, games, version) values (?, ?, ?, ?, 1, 0)")
                .params(progress, player.id(), topic.id(), xp).update();
        jdbc.sql("insert into topic_month (id, topic_progress_id, player, topic, month, xp) values (?, ?, ?, ?, ?, ?)")
                .params(UUID.randomUUID(), progress, player.id(), topic.id(), LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1), xp).update();
    }

    MvcTestResult get(PlayerIdentifier me, String uri, Object... variables) {
        return mvc.get().uri(uri.startsWith("/") ? uri : "/api/screens/" + uri, variables).with(jwt().jwt(it -> it.subject(me.id().toString()))).exchange();
    }

    JsonNode screen(PlayerIdentifier me, String uri, Object... variables) throws UnsupportedEncodingException {
        MvcTestResult result = get(me, uri, variables);
        assertThat(result).hasStatusOk();
        return json.readTree(result.getResponse().getContentAsString());
    }

    static List<String> names(JsonNode topics) {
        return topics.valueStream().map(it -> it.path("name").asString()).toList();
    }
}
