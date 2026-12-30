package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import com.jayway.jsonpath.JsonPath;
import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** La modération vue d'un client HTTP : signaler, lire les files, décider. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ModerationScreensTests {

    @Autowired MockMvcTester mvc;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired GameService games;
    @Autowired QuestionService questions;
    @Autowired JdbcClient jdbc;

    final UUID ada = UUID.randomUUID();
    final UUID bob = UUID.randomUUID();
    String topic;
    String question;
    UUID game;

    @BeforeEach
    void aPlayedQuestion() throws Exception {
        for (UUID player : new UUID[] {ada, bob}) {
            accounts.register(new AccountIdentifier(player), new Email(player + "@joutio.test"), null);
            await().atMost(Duration.ofSeconds(5)).until(() -> players.find(new PlayerIdentifier(player)).isPresent());
        }
        accounts.grantPremium(new AccountIdentifier(ada), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        accounts.grantStaff(new AccountIdentifier(ada));
        topic = read(call(ada, HttpMethod.POST, "/api/topics", "{\"names\":{},\"descriptions\":{},\"titles\":{},\"questions\":[],\"members\":[]}"), "$.topicId");
        call(ada, HttpMethod.PUT, "/api/topics/{id}/names/fr", "{\"name\":\"Signalés\"}", topic);
        call(ada, HttpMethod.PUT, "/api/topics/{id}/category", "{\"category\":\"GENERAL\"}", topic);
        String content = "{\"text\":\"Capitale ?\",\"answers\":{\"A\":\"Paris\",\"B\":\"Lyon\",\"C\":\"Lille\",\"D\":\"Nice\"},\"imageAlt\":null}";
        for (int i = 0; i < 7; i++) {
            String id = read(call(ada, HttpMethod.POST, "/api/topics/{id}/questions",
                    "{\"contents\":{\"fr\":" + content + "},\"correctAnswer\":\"A\",\"imageUrl\":null}", topic), "$.questionId");
            if (read(call(ada, HttpMethod.GET, "/api/screens/workshop/{t}/questions/{q}", null, topic, id), "$.status").equals("PENDING")) {
                call(ada, HttpMethod.PUT, "/api/questions/{id}/approval", null, id);
            }
        }
        TopicIdentifier id = new TopicIdentifier(UUID.fromString(topic));
        var approved = questions.identifiers(QuestionStatus.APPROVED);
        var played = List.copyOf(questions.byId(approved).values().stream().filter(it -> it.getTopic().pointsTo(id)).toList());
        game = games.create(new PlayedTopic(new TopicIdentifier(UUID.fromString(topic)), Map.of(Language.FR, new TopicName("Signalés")),
                        TopicCategory.GENERAL, null, null, false, Set.of()),
                new Opponents(new PlayerIdentifier(bob), new PlayerIdentifier(ada), 1200, 1200, null), played).id();
        games.forfeit(new com.joutio.game.identifier.GameIdentifier(game), new PlayerIdentifier(ada));
        question = played.getFirst().getId().id().toString();
    }

    @Test
    void theTeamNeverSeesWhoReported() throws Exception {
        report();

        MvcTestResult queue = call(ada, HttpMethod.GET, "/api/screens/workshop/{t}/moderation", null, topic);
        assertThat(queue).hasStatusOk();
        assertThat(read(queue, "$.reported[0].openReports")).isEqualTo("1");
        assertThat(read(queue, "$.reported[0].reasons[0].reason")).isEqualTo("ANSWERS");
        MvcTestResult screen = call(ada, HttpMethod.GET, "/api/screens/workshop/{t}/questions/{q}/reports", null, topic, question);
        assertThat(screen).hasStatusOk();
        assertThat(read(screen, "$.open[0].comment")).isEqualTo("faux");
        String reportId = read(screen, "$.open[0].reportId");
        MvcTestResult highlighted = call(ada, HttpMethod.GET, "/api/screens/workshop/reports/{r}", null, reportId);
        assertThat(read(highlighted, "$.highlight")).isEqualTo(reportId);
        assertThat(screen).bodyJson().extractingPath("$.reported").isNull();
        for (MvcTestResult read : new MvcTestResult[] {queue, screen, highlighted}) {
            assertThat(read.getResponse().getContentAsString()).doesNotContain(bob.toString(), "reporter");
        }
        assertThat(call(bob, HttpMethod.GET, "/api/screens/workshop/{t}/moderation", null, topic)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(call(ada, HttpMethod.GET, "/api/screens/workshop/reports/{r}", null, UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void bothQueuesFollowTheRequestedOrder() throws Exception {
        String first = question;
        report();
        question = questions.byId(questions.identifiers(QuestionStatus.APPROVED)).values().stream()
                .filter(it -> it.getTopic().pointsTo(new TopicIdentifier(UUID.fromString(topic))))
                .map(it -> it.getId().id().toString())
                .filter(it -> !it.equals(first))
                .findFirst().orElseThrow();
        report();
        call(ada, HttpMethod.POST, "/api/topics/{id}/members", "{\"playerId\":\"" + bob + "\",\"role\":\"WRITER\"}", topic);
        String older = propose("Première ?");
        String newer = propose("Seconde ?");

        assertThat(queue("", "$.pending.content[*].question.questionId")).containsExactly(newer, older);
        assertThat(queue("", "$.reported[*].questionId")).containsExactly(question, first);
        assertThat(queue("?sort=OLDEST", "$.pending.content[*].question.questionId")).containsExactly(older, newer);
        assertThat(queue("?sort=OLDEST", "$.reported[*].questionId")).containsExactly(first, question);
    }

    private String propose(String text) throws UnsupportedEncodingException {
        return read(call(bob, HttpMethod.POST, "/api/topics/{id}/questions", "{\"contents\":{\"fr\":{\"text\":\"" + text
                + "\",\"answers\":{\"A\":\"Un\",\"B\":\"Deux\",\"C\":\"Trois\",\"D\":\"Quatre\"},\"imageAlt\":null}},\"correctAnswer\":\"A\",\"imageUrl\":null}", topic), "$.questionId");
    }

    private List<String> queue(String query, String path) throws UnsupportedEncodingException {
        MvcTestResult screen = call(ada, HttpMethod.GET, "/api/screens/workshop/{t}/moderation" + query, null, topic);
        assertThat(screen).hasStatusOk();
        return JsonPath.read(screen.getResponse().getContentAsString(), path);
    }

    @Test
    void theWorkshopCountsWhatWaitsUntilTheManagerCloses() throws Exception {
        report();
        await().untilAsserted(() -> assertThat(read(call(ada, HttpMethod.GET, "/api/screens/workshop", null), "$.todo[0].todo"))
                .isEqualTo("1"));
        assertThat(read(call(ada, HttpMethod.GET, "/api/screens/workshop/{t}", null, topic), "$.moderationTodo")).isEqualTo("1");

        assertThat(call(ada, HttpMethod.PUT, "/api/questions/{q}/reports/closure", "{\"outcome\":\"DISMISSED\",\"note\":null}", question))
                .hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult screen = call(ada, HttpMethod.GET, "/api/screens/workshop/{t}/questions/{q}/reports", null, topic, question);
        String closed = read(admin(HttpMethod.GET, "/api/admin/screens/questions/{q}", null, question), "$.reports[0].reportId");
        assertThat(read(call(ada, HttpMethod.GET, "/api/screens/workshop/reports/{r}", null, closed), "$.highlight")).isEqualTo(closed);
        assertThat(read(screen, "$.open.length()")).isEqualTo("0");
        assertThat(read(screen, "$.history.lastOutcome")).isEqualTo("DISMISSED");
        assertThat(read(call(ada, HttpMethod.GET, "/api/screens/workshop", null), "$.todo.length()")).isEqualTo("0");
    }

    @Test
    void theStaffWorksThroughTheReportedQuestionsOfATopic() throws Exception {
        report();

        MvcTestResult dossier = admin(HttpMethod.GET, "/api/admin/screens/questions/{q}", null, question);
        assertThat(dossier).hasStatusOk();
        assertThat(read(dossier, "$.topic.topicId")).isEqualTo(topic);
        assertThat(read(dossier, "$.status")).isEqualTo("APPROVED");
        assertThat(read(dossier, "$.reports[0].reporter.playerId")).isEqualTo(bob.toString());
        assertThat(read(dossier, "$.reports[0].status")).isEqualTo("OPEN");
        assertThat(read(dossier, "$.reasons[0].reason")).isEqualTo("ANSWERS");
        assertThat(dossier).bodyJson().extractingPath("$.reported").isNull();
        assertThat(dossier).bodyJson().extractingPath("$.history").isNull();
        assertThat(dossier).bodyJson().extractingPath("$.actions").asArray().contains("EDIT", "SUSPEND", "ARCHIVE").doesNotContain("REINSTATE");
        assertThat(read(dossier, "$.queue[0]")).isEqualTo(question);

        assertThat(call(ada, HttpMethod.PUT, "/api/questions/{q}/reports/closure", "{\"outcome\":\"DISMISSED\",\"note\":null}", question))
                .hasStatus(HttpStatus.NO_CONTENT);

        dossier = admin(HttpMethod.GET, "/api/admin/screens/questions/{q}", null, question);
        assertThat(read(dossier, "$.queue.length()")).isEqualTo("0");
        assertThat(read(dossier, "$.reports[0].status")).isEqualTo("DISMISSED");
        assertThat(read(dossier, "$.reasons.length()")).isEqualTo("0");
        assertThat(read(dossier, "$.history.closedCount")).isEqualTo("1");
    }

    @Test
    void theStaffActionsFollowTheStateOfTheQuestion() throws Exception {
        assertThat(admin(HttpMethod.PUT, "/api/admin/questions/{q}/suspension", "{\"note\":null}", question)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(admin(HttpMethod.GET, "/api/admin/screens/questions/{q}", null, question)).bodyJson()
                .extractingPath("$.actions").asArray().contains("REINSTATE", "ARCHIVE").doesNotContain("SUSPEND");

        assertThat(call(ada, HttpMethod.PUT, "/api/questions/{q}/archive", "{\"note\":null}", question)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(admin(HttpMethod.GET, "/api/admin/screens/questions/{q}", null, question)).bodyJson()
                .extractingPath("$.actions").asArray().contains("RESTORE").doesNotContain("REINSTATE", "ARCHIVE");
    }

    @Test
    void aPlayerReadsNoStaffQuestion() {
        assertThat(call(bob, HttpMethod.GET, "/api/admin/screens/questions/{q}", null, question)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(admin(HttpMethod.GET, "/api/admin/screens/questions/{q}", null, UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void anUnknownReportCannotBeResolved() {
        assertThat(admin(HttpMethod.PUT, "/api/admin/user-report-threads/{t}/reports/{r}/resolution", "{\"resolution\":\"RESOLVED\"}",
                UUID.randomUUID(), UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void theStaffReadsEveryPlayerAndCombinesTheFilters() throws Exception {
        assertThat(staffPlayers("size=50")).contains(ada.toString(), bob.toString());
        assertThat(staffPlayers("q=" + bob)).containsExactly(bob.toString());
        assertThat(staffPlayers("q=" + bob + "&premium=true")).isEmpty();
        assertThat(staffPlayers("q=" + ada + "&premium=true")).containsExactly(ada.toString());

        assertThat(staffPlayers("q=" + bob + "&staff=true")).isEmpty();
        assertThat(staffPlayers("q=" + ada + "&staff=true&premium=true")).containsExactly(ada.toString());

        reportPlayer("SPAM");

        assertThat(staffPlayers("q=" + ada + "&reports=OPEN&reasons=SPAM,CHEATING&premium=true")).containsExactly(ada.toString());
        assertThat(staffPlayers("q=" + ada + "&reasons=CHEATING")).isEmpty();
        assertThat(staffPlayers("q=" + ada + "&reports=CLOSED")).isEmpty();
        assertThat(staffPlayers("q=" + bob + "&reports=OPEN")).isEmpty();
        // Ceux qui n'ont jamais été signalés viennent après.
        assertThat(staffPlayers("sort=RECENT_REPORT&size=50")).startsWith(ada.toString());
        assertThat(staffPlayers("sort=MOST_REPORTS&size=50")).contains(ada.toString());

        accounts.suspend(new AccountIdentifier(bob), SuspensionReason.CHEATING, null, null, AccountIdentifier.SYSTEM);
        assertThat(staffPlayers("q=" + bob + "&status=SUSPENDED")).containsExactly(bob.toString());
        assertThat(staffPlayers("q=" + bob + "&status=ACTIVE")).isEmpty();
        assertThat(staffPlayers("q=" + ada + "&status=ACTIVE")).containsExactly(ada.toString());

        accounts.delete(new AccountIdentifier(bob));
        assertThat(staffPlayers("q=" + bob)).isEmpty();
    }

    @Test
    void theFileCountsTheReportsAndTheirPageListsThem() throws Exception {
        reportPlayer("SPAM");

        MvcTestResult file = admin(HttpMethod.GET, "/api/admin/screens/players/{u}", null, ada);
        assertThat(file).hasStatusOk();
        assertThat(read(file, "$.openReports")).isEqualTo("1");
        assertThat(read(file, "$.closedReports")).isEqualTo("0");
        assertThat(read(file, "$.openReasons[0].reason")).isEqualTo("SPAM");
        assertThat(read(file, "$.latestReports[0].reporter.playerId")).isEqualTo(bob.toString());
        assertThat(read(file, "$.currentPremium.source")).isEqualTo("MANUAL");
        assertThat(read(file, "$.profile.player.playerId")).isEqualTo(ada.toString());

        assertThat(admin(HttpMethod.PUT, "/api/admin/user-report-threads/{t}/reports/{r}/resolution", "{\"resolution\":\"DISMISSED\"}",
                read(file, "$.latestReports[0].report.threadId"), read(file, "$.latestReports[0].report.reportId"))).hasStatus(HttpStatus.NO_CONTENT);
        await().untilAsserted(() -> assertThat(accounts.find(new AccountIdentifier(ada)).orElseThrow().getOpenReports()).isZero());

        MvcTestResult judged = admin(HttpMethod.GET, "/api/admin/screens/players/{u}", null, ada);
        assertThat(read(judged, "$.latestReports.length()")).isEqualTo("0");
        assertThat(read(judged, "$.closedReports")).isEqualTo("1");
        assertThat(staffPlayers("q=" + ada + "&reports=OPEN")).isEmpty();
        assertThat(staffPlayers("q=" + ada + "&reports=CLOSED&reasons=SPAM")).containsExactly(ada.toString());

        MvcTestResult closed = admin(HttpMethod.GET, "/api/admin/screens/players/{u}/reports?closed=true&reason=SPAM", null, ada);
        assertThat(read(closed, "$.total")).isEqualTo("1");
        assertThat(read(closed, "$.reports.content[0].report.status")).isEqualTo("DISMISSED");
        MvcTestResult other = admin(HttpMethod.GET, "/api/admin/screens/players/{u}/reports?closed=true&reason=CHEATING", null, ada);
        assertThat(read(other, "$.total")).isEqualTo("1");
        assertThat(read(other, "$.reasons[0].count")).isEqualTo("1");
        assertThat(read(other, "$.reports.totalElements")).isEqualTo("0");
        assertThat(read(admin(HttpMethod.GET, "/api/admin/screens/players/{u}/reports", null, ada), "$.total")).isEqualTo("0");
    }

    @Test
    void theStaffClosesEveryOpenReportAtOnceAndReadsWhatItCanDo() throws Exception {
        UUID carol = UUID.randomUUID();
        accounts.register(new AccountIdentifier(carol), new Email(carol + "@joutio.test"), null);
        for (UUID reporter : new UUID[] {ada, carol}) {
            assertThat(call(reporter, HttpMethod.POST, "/api/players/{p}/reports", "{\"reasons\":[\"CHEATING\"],\"comment\":null,\"gameId\":null}", bob))
                    .hasStatus(HttpStatus.NO_CONTENT);
        }
        assertThat(actions(bob)).containsExactly("SUSPEND", "CLOSE_REPORTS", "GRANT_PREMIUM", "DELETE");

        String closure = "/api/admin/users/{u}/reports/closure";
        String body = "{\"outcome\":\"RESOLVED\",\"note\":\"Vu\"}";
        assertThat(call(carol, HttpMethod.PUT, closure, body, bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(admin(HttpMethod.PUT, closure, body, UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(admin(HttpMethod.PUT, closure, body, carol)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(admin(HttpMethod.PUT, closure, body, bob)).hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult closed = admin(HttpMethod.GET, "/api/admin/screens/players/{u}/reports?closed=true", null, bob);
        assertThat(read(closed, "$.total")).isEqualTo("2");
        assertThat(read(closed, "$.reports.content[0].report.status")).isEqualTo("RESOLVED");
        assertThat(read(closed, "$.reports.content[1].report.resolutionNote")).isEqualTo("Vu");
        assertThat(actions(bob)).containsExactly("SUSPEND", "GRANT_PREMIUM", "DELETE");

        accounts.suspend(new AccountIdentifier(bob), SuspensionReason.CHEATING, null, null, AccountIdentifier.SYSTEM);
        assertThat(actions(bob)).containsExactly("REINSTATE", "GRANT_PREMIUM", "DELETE");
        assertThat(actions(AccountIdentifier.SYSTEM.id())).isEmpty();
    }

    @Test
    void theStaffGrantsPremiumThenWithdrawsItWithANote() throws Exception {
        assertThat(read(admin(HttpMethod.GET, "/api/admin/screens/players/{u}", null, bob), "$.account.staff")).isEqualTo("false");
        assertThat(admin(HttpMethod.PUT, "/api/admin/users/{u}/premium", "{\"durationDays\":1}", bob)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(actions(bob)).containsExactly("SUSPEND", "REVOKE_PREMIUM", "DELETE");

        String revocation = "/api/admin/users/{u}/premium/revocation";
        assertThat(call(bob, HttpMethod.PUT, revocation, "{\"note\":null}", bob)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(admin(HttpMethod.PUT, revocation, "{\"note\":\"Essai fini\"}", bob)).hasStatus(HttpStatus.NO_CONTENT);

        MvcTestResult file = admin(HttpMethod.GET, "/api/admin/screens/players/{u}", null, bob);
        assertThat(read(file, "$.premiums[0].revocationNote")).isEqualTo("Essai fini");
        assertThat(read(file, "$.premiums[0].revokedBy")).isEqualTo(ada.toString());
        assertThat(actions(bob)).containsExactly("SUSPEND", "GRANT_PREMIUM", "DELETE");
        // Rien à retirer : rien ne change.
        assertThat(admin(HttpMethod.PUT, revocation, "{\"note\":null}", bob)).hasStatus(HttpStatus.NO_CONTENT);
    }

    private List<String> actions(UUID player) throws UnsupportedEncodingException {
        MvcTestResult file = admin(HttpMethod.GET, "/api/admin/screens/players/{u}", null, player);
        assertThat(file).hasStatusOk();
        return JsonPath.read(file.getResponse().getContentAsString(), "$.actions");
    }

    @Test
    void aPlayerReadsNoStaffPlayer() {
        for (String path : new String[] {"", "/" + ada, "/" + ada + "/reports"}) {
            assertThat(call(bob, HttpMethod.GET, "/api/admin/screens/players" + path, null)).hasStatus(HttpStatus.FORBIDDEN);
        }
        assertThat(admin(HttpMethod.GET, "/api/admin/screens/players/{u}", null, UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void aReportOpensTheFileOfItsTargetUntilItIsErased() throws Exception {
        reportPlayer("SPAM");
        String report = read(admin(HttpMethod.GET, "/api/admin/screens/players/{u}", null, ada), "$.latestReports[0].report.reportId");
        String path = "/api/admin/screens/user-reports/{r}";

        MvcTestResult file = admin(HttpMethod.GET, path, null, report);
        assertThat(file).hasStatusOk();
        assertThat(read(file, "$.account.userId")).isEqualTo(ada.toString());
        assertThat(call(bob, HttpMethod.GET, path, null, report)).hasStatus(HttpStatus.FORBIDDEN);

        accounts.delete(new AccountIdentifier(bob));
        await().untilAsserted(() -> assertThat(admin(HttpMethod.GET, path, null, report)).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:user:reportNotFound"));
    }

    @Test
    void theEntryCountsThePlayersAndTheNoticesThatWait() throws Exception {
        jdbc.sql("delete from content_notice").update();
        jdbc.sql("update player_report set status = 'DISMISSED' where status = 'OPEN'").update();
        assertThat(waiting()).containsExactly("0", "0");
        UUID carol = UUID.randomUUID();
        accounts.register(new AccountIdentifier(carol), new Email(carol + "@joutio.test"), null);
        // Deux signalements, un seul joueur à juger.
        for (UUID reporter : new UUID[] {ada, carol}) {
            assertThat(call(reporter, HttpMethod.POST, "/api/players/{p}/reports", "{\"reasons\":[\"SPAM\"],\"comment\":null,\"gameId\":null}", bob))
                    .hasStatus(HttpStatus.NO_CONTENT);
        }
        String notice = notice();
        assertThat(waiting()).containsExactly("1", "1");

        assertThat(admin(HttpMethod.PUT, "/api/admin/users/{u}/reports/closure", "{\"outcome\":\"DISMISSED\",\"note\":null}", bob)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(waiting()).containsExactly("0", "1");
        assertThat(admin(HttpMethod.POST, "/api/admin/content-notices/{id}/decision", "{\"decision\":\"REJECTED\",\"reason\":\"Non\"}", notice)).hasStatusOk();
        assertThat(waiting()).containsExactly("0", "0");
        assertThat(call(bob, HttpMethod.GET, "/api/admin/screens/moderation", null)).hasStatus(HttpStatus.FORBIDDEN);
    }

    private List<String> waiting() throws UnsupportedEncodingException {
        MvcTestResult home = admin(HttpMethod.GET, "/api/admin/screens/moderation", null);
        assertThat(home).hasStatusOk();
        return List.of(read(home, "$.players"), read(home, "$.notices"));
    }

    private String notice() throws UnsupportedEncodingException {
        var sent = mvc.method(HttpMethod.POST).uri("/api/public/content-notices").header("X-Forwarded-For", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Ana\",\"email\":\"ana@example.test\",\"quality\":\"THIRD_PARTY\","
                        + "\"contentUrl\":\"https://joutio.com/x\",\"category\":\"COPYRIGHT\",\"description\":\"Cette image est la mienne, sans droit.\",\"goodFaith\":true}")
                .exchange();
        assertThat(sent).hasStatus(HttpStatus.ACCEPTED);
        return read(sent, "$.id");
    }

    @Test
    void anyoneSendsANoticeAndTheStaffDecides() throws Exception {
        String notice = "{\"name\":\"Ana\",\"email\":\"ana@example.test\",\"quality\":\"THIRD_PARTY\",\"contentUrl\":\"https://joutio.com/x\","
                + "\"category\":\"COPYRIGHT\",\"description\":\"Cette image est la mienne, sans droit.\",\"goodFaith\":true}";
        var sent = mvc.method(HttpMethod.POST).uri("/api/public/content-notices").header("X-Forwarded-For", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON).content(notice).exchange();
        assertThat(sent).hasStatus(HttpStatus.ACCEPTED);
        String id = read(sent, "$.id");
        assertThat(mvc.method(HttpMethod.POST).uri("/api/public/content-notices").contentType(MediaType.APPLICATION_JSON)
                .content(notice.replace("\"Ana\"", "\"\"")).exchange())
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:notice:invalid");

        assertThat(admin(HttpMethod.POST, "/api/admin/content-notices/{id}/decision",
                "{\"decision\":\"REJECTED\",\"reason\":\"Non\"}", id)).hasStatusOk().bodyJson().extractingPath("$.status")
                .isEqualTo("REJECTED");
        assertThat(admin(HttpMethod.GET, "/api/admin/screens/content-notices?decided=true", null)).hasStatusOk()
                .bodyJson().extractingPath("$.notices.content[*].noticeId").asArray().contains(id);
        assertThat(call(bob, HttpMethod.GET, "/api/admin/screens/content-notices", null)).hasStatus(HttpStatus.FORBIDDEN);
    }

    private List<String> staffPlayers(String query) throws UnsupportedEncodingException {
        MvcTestResult found = admin(HttpMethod.GET, "/api/admin/screens/players?" + query, null);
        assertThat(found).hasStatusOk();
        return JsonPath.read(found.getResponse().getContentAsString(), "$.content[*].account.userId");
    }

    /** Bob signale Ada. */
    private void reportPlayer(String reason) {
        assertThat(call(bob, HttpMethod.POST, "/api/players/{p}/reports", "{\"reasons\":[\"" + reason + "\"],\"comment\":null,\"gameId\":null}", ada))
                .hasStatus(HttpStatus.NO_CONTENT);
        await().untilAsserted(() -> assertThat(accounts.find(new AccountIdentifier(ada)).orElseThrow().getOpenReports()).isOne());
    }

    private void report() {
        assertThat(call(bob, HttpMethod.POST, "/api/questions/{q}/reports",
                "{\"gameId\":\"" + game + "\",\"reasons\":[\"ANSWERS\"],\"comment\":\"faux\",\"language\":\"fr\"}", question))
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    private MvcTestResult call(UUID me, HttpMethod method, String path, String body, Object... variables) {
        var request = mvc.method(method).uri(path, variables).with(jwt().jwt(it -> it.subject(me.toString())));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return request.exchange();
    }

    private MvcTestResult admin(HttpMethod method, String path, String body, Object... variables) {
        var request = mvc.method(method).uri(path, variables)
                .with(jwt().jwt(it -> it.subject(ada.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return request.exchange();
    }

    private static String read(MvcTestResult result, String path) throws UnsupportedEncodingException {
        return JsonPath.read(result.getResponse().getContentAsString(), path).toString();
    }
}
