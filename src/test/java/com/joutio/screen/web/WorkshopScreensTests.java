package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.jayway.jsonpath.JsonPath;
import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.player.valueobject.Pseudonym;
import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** L'atelier vu d'un client HTTP : créer, inviter, lire les écrans. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class WorkshopScreensTests {

    @Autowired MockMvcTester mvc;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;

    static final String EMPTY_TOPIC = "{\"names\":{},\"descriptions\":{},\"titles\":{},\"questions\":[],\"members\":[]}";

    final UUID ada = UUID.randomUUID();
    final UUID bob = UUID.randomUUID();
    final String bobName = "Bob_" + bob.toString().substring(0, 8);

    @BeforeEach
    void register() {
        for (UUID player : new UUID[] {ada, bob}) {
            accounts.register(new AccountIdentifier(player), new Email(player + "@joutio.test"), null);
            await().atMost(Duration.ofSeconds(5)).until(() -> players.find(new PlayerIdentifier(player)).isPresent());
        }
        players.updatePseudonym(new PlayerIdentifier(bob), new Pseudonym(bobName));
        accounts.grantPremium(new AccountIdentifier(ada), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
    }

    MvcTestResult call(UUID me, HttpMethod method, String path, String body, Object... variables) {
        var request = mvc.method(method).uri(path, variables).with(jwt().jwt(it -> it.subject(me.toString())));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return request.exchange();
    }

    String named(UUID me, String name) throws Exception {
        String topic = read(call(me, HttpMethod.POST, "/api/topics", EMPTY_TOPIC), "$.topicId");
        done(me, HttpMethod.PUT, "/api/topics/{id}/names/fr", "{\"name\":\"" + name + "\"}", topic);
        done(me, HttpMethod.PUT, "/api/topics/{id}/category", "{\"category\":\"GENERAL\"}", topic);
        return topic;
    }

    @Test
    void theManagedTopicsComeBeforeTheWrittenOnes() throws Exception {
        String managed = named(bob, "Géré");
        String written = named(ada, "Rédigé");
        done(ada, HttpMethod.POST, "/api/topics/{id}/members", "{\"playerId\":\"" + bob + "\",\"role\":\"WRITER\"}", written);

        MvcTestResult mine = call(bob, HttpMethod.GET, "/api/screens/workshop", null);

        assertThat(read(mine, "$.topics.content[0].topic.topicId")).isEqualTo(managed);
        assertThat(read(mine, "$.topics.content[1].topic.topicId")).isEqualTo(written);
    }

    @Test
    void aWriterSeesTheCreatorAndTheirOwnQuestionsAndQuits() throws Exception {
        String topic = named(ada, "Équipier");
        done(ada, HttpMethod.POST, "/api/topics/{id}/members", "{\"playerId\":\"" + bob + "\",\"role\":\"WRITER\"}", topic);
        String content = "{\"text\":\"Capitale ?\",\"answers\":{\"A\":\"Paris\",\"B\":\"Lyon\",\"C\":\"Lille\",\"D\":\"Nice\"},\"imageAlt\":null}";
        String question = read(call(bob, HttpMethod.POST, "/api/topics/{id}/questions",
                "{\"contents\":{\"fr\":" + content + "},\"correctAnswer\":\"A\",\"imageUrl\":null}", topic), "$.questionId");

        MvcTestResult mine = call(bob, HttpMethod.GET, "/api/screens/workshop", null);
        assertThat(read(mine, "$.topics.content[0].creatorPseudonym")).isNotBlank();
        MvcTestResult screen = call(bob, HttpMethod.GET, "/api/screens/workshop/{id}", null, topic);
        assertThat(read(screen, "$.actions")).contains("LEAVE");
        assertThat(read(screen, "$.members[0].role")).isEqualTo("CREATOR");
        assertThat(read(screen, "$.ownQuestions.pending")).isEqualTo("1");
        done(ada, HttpMethod.PUT, "/api/questions/{id}/approval", null, question);
        assertThat(read(call(bob, HttpMethod.GET, "/api/screens/workshop/{id}", null, topic), "$.ownQuestions.approved")).isEqualTo("1");

        assertThat(call(ada, HttpMethod.DELETE, "/api/topics/{id}/members/me", null, topic)).hasStatus(HttpStatus.FORBIDDEN);
        done(bob, HttpMethod.DELETE, "/api/topics/{id}/members/me", null, topic);
        done(bob, HttpMethod.DELETE, "/api/topics/{id}/members/me", null, topic);
        assertThat(call(bob, HttpMethod.GET, "/api/screens/workshop/{id}", null, topic)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(read(call(ada, HttpMethod.GET, "/api/screens/workshop/{id}", null, topic), "$.questions.count")).isEqualTo("1");
    }

    static String read(MvcTestResult result, String path) throws UnsupportedEncodingException {
        return JsonPath.read(result.getResponse().getContentAsString(), path).toString();
    }

    @Test
    void aTopicIsSavedWithEverythingItsCreatorTypedOrNotAtAll() throws Exception {
        String question = "{\"contents\":{\"fr\":{\"text\":\"Qui ?\",\"answers\":{\"A\":\"Un\",\"B\":\"Deux\",\"C\":\"Trois\",\"D\":\"Quatre\"}}},\"correctAnswer\":\"A\"}";
        String sheet = "{\"names\":{\"fr\":\"Saisi\"},\"descriptions\":{},\"category\":\"GENERAL\",\"titles\":{\"fr\":{\"OR\":\"Maître\"}},"
                + "\"questions\":[" + question + "],\"members\":[{\"playerId\":\"" + bob + "\",\"role\":\"WRITER\"}]}";

        String topic = read(call(ada, HttpMethod.POST, "/api/topics", sheet), "$.topicId");

        MvcTestResult screen = call(ada, HttpMethod.GET, "/api/screens/workshop/{id}", null, topic);
        assertThat(read(screen, "$.names.fr")).isEqualTo("Saisi");
        assertThat(read(screen, "$.titles.fr.OR")).isEqualTo("Maître");
        assertThat(read(screen, "$.questions.count")).isEqualTo("1");
        assertThat(read(screen, "$.members.length()")).isEqualTo("2");

        // Bob n'a pas Premium : il ne peut pas être administrateur, et rien n'est créé.
        assertThat(call(ada, HttpMethod.POST, "/api/topics", sheet.replace("Saisi", "Refusé").replace("WRITER", "ADMIN"))).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(read(call(ada, HttpMethod.GET, "/api/screens/workshop", null), "$.topics.content.length()")).isEqualTo("1");
    }

    @Test
    void aPlayerCreatesATopicInvitesAWriterAndReadsTheWorkshop() throws Exception {
        MvcTestResult created = call(ada, HttpMethod.POST, "/api/topics", EMPTY_TOPIC);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String topic = read(created, "$.topicId");
        assertThat(call(ada, HttpMethod.GET, "/api/screens/workshop/{id}", null, topic)).hasStatusOk().bodyJson()
                .extractingPath("$.category").isNull();
        assertThat(call(ada, HttpMethod.GET, "/api/screens/workshop", null)).hasStatusOk().bodyJson()
                .extractingPath("$.topics.content[0].topic.name").isEqualTo("Sujet sans nom");
        done(ada, HttpMethod.PUT, "/api/topics/{id}/names/fr", "{\"name\":\"Atelier\"}", topic);
        done(ada, HttpMethod.PUT, "/api/topics/{id}/descriptions/fr", "{\"description\":\"Un essai\"}", topic);
        done(ada, HttpMethod.PUT, "/api/topics/{id}/category", "{\"category\":\"GENERAL\"}", topic);

        assertThat(call(ada, HttpMethod.GET, "/api/screens/workshop/{id}/team/candidates?q=" + bobName.toLowerCase(), null, topic))
                .hasStatusOk().bodyJson().extractingPath("$.players[0].player.pseudonym").isEqualTo(bobName);
        assertThat(call(ada, HttpMethod.POST, "/api/topics/{id}/members", "{\"playerId\":\"" + bob + "\",\"role\":\"WRITER\"}", topic))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(call(ada, HttpMethod.PUT, "/api/topics/{id}/titles/fr", "{\"titles\":{\"OR\":\"Maître\"}}", topic))
                .hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult screen = call(ada, HttpMethod.GET, "/api/screens/workshop/{id}", null, topic);
        assertThat(screen).hasStatusOk();
        assertThat(read(screen, "$.role")).isEqualTo("CREATOR");
        assertThat(read(screen, "$.descriptions.fr")).isEqualTo("Un essai");
        assertThat(read(screen, "$.titles.fr.OR")).isEqualTo("Maître");
        assertThat(read(screen, "$.members[1].player.pseudonym")).isEqualTo(bobName);
        assertThat(read(screen, "$.questions.max")).isEqualTo("150");

        MvcTestResult mine = call(bob, HttpMethod.GET, "/api/screens/workshop", null);
        assertThat(mine).hasStatusOk();
        assertThat(read(mine, "$.topics.content[0].topic.name")).isEqualTo("Atelier");
        assertThat(read(mine, "$.topics.content[0].role")).isEqualTo("WRITER");
        assertThat(read(mine, "$.quota.maxPublishedTopics")).isEqualTo("1");

        assertThat(call(bob, HttpMethod.GET, "/api/screens/workshop/{id}/team/candidates?q=", null, topic)).hasStatusOk();
        assertThat(call(bob, HttpMethod.DELETE, "/api/topics/{id}", null, topic)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(call(UUID.randomUUID(), HttpMethod.GET, "/api/screens/workshop/{id}", null, topic)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(call(ada, HttpMethod.GET, "/api/screens/workshop/{id}", null, UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(call(ada, HttpMethod.GET, "/api/screens/workshop/same-name?name=ab", null)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(call(ada, HttpMethod.PUT, "/api/topics/{id}/banner", "{\"url\":\"" + "x".repeat(1025) + "\"}", topic))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void aWriterProposesAQuestionAndTheManagerModeratesIt() throws Exception {
        String topic = named(ada, "Questions");
        call(ada, HttpMethod.POST, "/api/topics/{id}/members", "{\"playerId\":\"" + bob + "\",\"role\":\"WRITER\"}", topic);
        String content = "{\"text\":\"Capitale ?\",\"answers\":{\"A\":\"Paris\",\"B\":\"Lyon\",\"C\":\"Lille\",\"D\":\"Nice\"},\"imageAlt\":null}";

        MvcTestResult created = call(bob, HttpMethod.POST, "/api/topics/{id}/questions",
                "{\"contents\":{\"fr\":" + content + "},\"correctAnswer\":\"A\",\"imageUrl\":null}", topic);
        assertThat(created).hasStatus(HttpStatus.CREATED);
        String question = read(created, "$.questionId");
        assertThat(created.getResponse().getHeader("Location")).isEqualTo("/api/screens/workshop/" + topic + "/questions/" + question);
        assertThat(call(bob, HttpMethod.POST, "/api/topics/{id}/questions", "{\"contents\":{},\"correctAnswer\":\"A\",\"imageUrl\":null}", topic))
                .hasStatus(HttpStatus.BAD_REQUEST);

        done(bob, HttpMethod.PUT, "/api/questions/{id}/contents/en", content.replace("Capitale", "Capital"), question);
        done(bob, HttpMethod.PUT, "/api/questions/{id}/correct-answer", "{\"correctAnswer\":\"B\"}", question);
        done(bob, HttpMethod.PUT, "/api/questions/{id}/image", "{\"url\":\"http://image\"}", question);
        assertThat(read(call(bob, HttpMethod.GET, "/api/screens/workshop/{id}/questions?illustrated=true", null, topic), "$.page.totalElements")).isEqualTo("1");
        assertThat(read(call(bob, HttpMethod.GET, "/api/screens/workshop/{id}/questions?illustrated=false", null, topic), "$.page.totalElements")).isEqualTo("0");
        done(bob, HttpMethod.DELETE, "/api/questions/{id}/image", null, question);
        done(ada, HttpMethod.PUT, "/api/questions/{id}/rejection", "{\"reason\":\"Trop facile\"}", question);
        assertThat(call(ada, HttpMethod.PUT, "/api/questions/{id}/rejection", "{\"reason\":\"" + "x".repeat(501) + "\"}", question))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(call(bob, HttpMethod.GET, "/api/screens/workshop/{t}/questions/{q}", null, topic, question)).hasStatusOk().bodyJson()
                .extractingPath("$.rejectionReason").isEqualTo("Trop facile");
        done(bob, HttpMethod.PUT, "/api/questions/{id}/resubmission", null, question);
        done(ada, HttpMethod.PUT, "/api/questions/{id}/approval", null, question);
        assertThat(call(bob, HttpMethod.PUT, "/api/questions/{id}/correct-answer", "{\"correctAnswer\":\"C\"}", question))
                .hasStatus(HttpStatus.FORBIDDEN);

        MvcTestResult list = call(bob, HttpMethod.GET, "/api/screens/workshop/{id}/questions?q=capitale&translated=true&sort=ALPHABETICAL", null, topic);
        assertThat(list).hasStatusOk().bodyJson().extractingPath("$.page.content[0].text").isEqualTo("Capitale ?");
        assertThat(read(list, "$.page.content[0].mine")).isEqualTo("true");
        assertThat(read(list, "$.questions.count")).isEqualTo("1");

        accounts.grantStaff(new AccountIdentifier(ada));
        assertThat(admin(ada, HttpMethod.PUT, "/api/admin/questions/" + question + "/suspension", "{\"note\":\"Vérifier\"}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        done(ada, HttpMethod.PUT, "/api/questions/{id}/reinstatement", "{\"note\":null}", question);
        done(ada, HttpMethod.PUT, "/api/questions/{id}/archive", "{\"note\":\"Doublon\"}", question);
        done(ada, HttpMethod.DELETE, "/api/questions/{id}/archive", null, question);
        done(ada, HttpMethod.DELETE, "/api/questions/{id}", null, question);
        assertThat(call(ada, HttpMethod.GET, "/api/screens/workshop/{t}/questions/{q}", null, topic, question)).hasStatus(HttpStatus.NOT_FOUND);
    }

    MvcTestResult admin(UUID me, HttpMethod method, String path, String body) {
        var request = mvc.method(method).uri(path)
                .with(jwt().jwt(it -> it.subject(me.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return request.exchange();
    }

    void done(UUID me, HttpMethod method, String path, String body, Object... variables) {
        assertThat(call(me, method, path, body, variables)).as(path).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void theStaffManagesASystemTopic() throws Exception {
        String topic = named(AccountIdentifier.SYSTEM.id(), "Système");
        accounts.grantStaff(new AccountIdentifier(bob));

        MvcTestResult screen = call(bob, HttpMethod.GET, "/api/screens/workshop/{id}", null, topic);
        assertThat(screen).hasStatusOk().bodyJson().extractingPath("$.role").isNull();
        assertThat(screen).bodyJson().extractingPath("$.actions").asArray()
                .containsExactlyInAnyOrder("EDIT", "PUBLISH", "DELETE", "ADD_QUESTION", "MANAGE_TEAM", "ADD_MEMBERS", "MODERATE",
                        "CLOSE", "UNMARK_OFFICIAL");

        done(bob, HttpMethod.PUT, "/api/topics/{id}/names/fr", "{\"name\":\"Système revu\"}", topic);
        assertThat(call(bob, HttpMethod.GET, "/api/screens/workshop/{id}", null, topic)).bodyJson()
                .extractingPath("$.names.fr").isEqualTo("Système revu");
        assertThat(call(ada, HttpMethod.GET, "/api/screens/workshop/{id}", null, topic)).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void theStaffClosesATopicAndReopensIt() throws Exception {
        String topic = named(ada, "Fermeture");
        accounts.grantStaff(new AccountIdentifier(bob));
        var staff = jwt().jwt(it -> it.subject(bob.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        assertThat(mvc.put().uri("/api/admin/topics/{id}/closure", topic).with(staff).contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Illicite\"}")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.put().uri("/api/admin/topics/{id}/official", topic).with(staff)).hasStatus(HttpStatus.NO_CONTENT);
        var closed = mvc.get().uri("/api/admin/screens/topics?scope=ALL&closed=true&q=Fermeture");
        assertThat(closed.with(staff)).hasStatusOk().bodyJson().asString().contains(topic);
        assertThat(mvc.delete().uri("/api/admin/topics/{id}/closure", topic).with(staff)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(closed.with(staff)).hasStatusOk().bodyJson().asString().doesNotContain(topic);
        assertThat(call(ada, HttpMethod.DELETE, "/api/admin/topics/{id}/closure", null, topic)).hasStatus(HttpStatus.FORBIDDEN);
    }
}
