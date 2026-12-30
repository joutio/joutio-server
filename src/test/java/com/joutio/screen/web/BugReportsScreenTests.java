package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;

/** Un bug signalé, de l'app ou du site jusqu'à Modération › Bugs. */
class BugReportsScreenTests extends ScreenTestSupport {

    static final String BUGS = "/api/admin/screens/bug-reports";

    PlayerIdentifier staff;

    @BeforeEach
    void aStaffMember() {
        jdbc.sql("delete from bug_report").update();
        staff = player();
        accounts.grantStaff(new AccountIdentifier(staff.id()));
    }

    @Test
    void aPlayerReportsABugAndTheStaffClosesIt() throws Exception {
        PlayerIdentifier ana = player("Bug_Ana");
        assertThat(report(ana, """
                {"description": "  Le bouton Jouer ne répond plus.  ", "platform": "ANDROID", "appVersion": "0.42.0", "clientVersion": "0.41.0",
                 "device": "Android 16 · OnePlus 15"}""")).hasStatus(HttpStatus.CREATED);

        assertThat(screen(staff, "/api/admin/screens/moderation").path("bugs").asInt()).isOne();
        JsonNode queue = screen(staff, BUGS);
        assertThat(queue.path("waiting").asInt()).isOne();
        String id = queue.path("bugs").path("content").get(0).path("bugId").asString();
        JsonNode bug = screen(staff, BUGS + "/{id}", id);
        assertThat(bug.path("description").asString()).isEqualTo("Le bouton Jouer ne répond plus.");
        assertThat(bug.path("platform").asString()).isEqualTo("ANDROID");
        assertThat(bug.path("clientVersion").asString()).isEqualTo("0.41.0");
        assertThat(bug.path("serverVersion").asString()).isNotBlank();
        assertThat(bug.path("reporter").path("pseudonym").asString()).isEqualTo("Bug_Ana");
        assertThat(bug.path("actions").valueStream().map(JsonNode::asString)).containsExactly("CLOSE");

        assertThat(post(staff, "/api/admin/bug-reports/" + id + "/close", "")).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(screen(staff, BUGS).path("bugs").path("content")).isEmpty();
        JsonNode closed = screen(staff, BUGS + "?closed=true");
        assertThat(closed.path("waiting").asInt()).isZero();
        assertThat(closed.path("bugs").path("content").get(0).path("closedAt").isNull()).isFalse();
        assertThat(screen(staff, BUGS + "/{id}", id).path("actions")).isEmpty();
    }

    @Test
    void theSiteReportsWithoutAnAccountAndATrapStoresNothing() throws Exception {
        assertThat(submit("{\"description\": \"La page FAQ est vide.\", \"email\": \"\"}")).hasStatus(HttpStatus.ACCEPTED);
        assertThat(submit("{\"description\": \"La page FAQ est vide.\", \"website\": \"https://spam.test\"}")).hasStatus(HttpStatus.ACCEPTED);

        JsonNode bugs = screen(staff, BUGS).path("bugs").path("content");
        assertThat(bugs).hasSize(1);
        assertThat(bugs.get(0).path("platform").asString()).isEqualTo("SITE");
    }

    @Test
    void aBugIsDescribedAndItsScreenshotComesFromJoutio() {
        PlayerIdentifier ada = player();
        assertThat(report(ada, "{\"description\": \"  Bug  \", \"platform\": \"WEB\"}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(report(ada, "{\"description\": \"Le bouton Jouer ne répond plus.\"}")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(report(ada, "{\"description\": \"Le bouton Jouer ne répond plus.\", \"platform\": \"WEB\", \"screenshotUrl\": \"https://exemple.com/a.png\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void theSixthBugOfTheHourIsRefused() {
        PlayerIdentifier ada = player();
        String bug = "{\"description\": \"Le bouton Jouer ne répond plus.\", \"platform\": \"WEB\"}";
        for (int i = 0; i < 5; i++) {
            assertThat(report(ada, bug)).hasStatus(HttpStatus.CREATED);
        }
        assertThat(report(ada, bug)).hasStatus(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void aDeletedAccountLeavesTheBugWithoutItsNameNorItsScreenshot() {
        PlayerIdentifier ada = player();
        jdbc.sql("""
                insert into bug_report (id, description, platform, server_version, screenshot_url, reporter, received_at, version)
                values (?, 'Le bouton Jouer ne répond plus.', 'WEB', '1', 'https://media.joutio.test/a.png', ?, now(), 0)""")
                .params(UUID.randomUUID(), ada.id()).update();

        accounts.delete(new AccountIdentifier(ada.id()));

        await().untilAsserted(() -> assertThat(jdbc.sql("select count(*) from bug_report where reporter is null and screenshot_url is null")
                .query(Long.class).single()).isOne());
    }

    @Test
    void aPlayerReadsNoBug() {
        PlayerIdentifier ada = player();
        for (String uri : List.of(BUGS, BUGS + "/" + UUID.randomUUID())) {
            assertThat(get(ada, uri)).hasStatus(HttpStatus.FORBIDDEN);
        }
        assertThat(post(ada, "/api/admin/bug-reports/" + UUID.randomUUID() + "/close", "")).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(get(staff, BUGS + "/{id}", UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
    }

    private MvcTestResult report(PlayerIdentifier me, String body) {
        return post(me, "/api/bug-reports", body);
    }

    private MvcTestResult submit(String body) {
        return mvc.post().uri("/api/public/bug-reports").contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private MvcTestResult post(PlayerIdentifier me, String uri, String body) {
        return mvc.post().uri(uri).with(jwt().jwt(it -> it.subject(me.id().toString()))).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }
}
