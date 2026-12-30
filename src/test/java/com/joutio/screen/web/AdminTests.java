package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.AccountFilter;
import com.joutio.identity.valueobject.AccountReports;
import com.joutio.moderation.service.PlayerReportService;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.player.identifier.PlayerIdentifier;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;

/** L'administration des comptes : qui y entre, la recherche, le dossier et les décisions. */
class AdminTests extends ScreenTestSupport {

    @Autowired PlayerReportService reports;

    PlayerIdentifier staff;

    @BeforeEach
    void aStaffMember() {
        staff = player();
        accounts.grantStaff(new AccountIdentifier(staff.id()));
    }

    @Test
    void onlyStaffReadsTheAdministration() throws IOException {
        PlayerIdentifier ordinary = player();
        JsonNode paths = json.readTree(new ClassPathResource("contract/openapi.json").getInputStream()).path("paths");
        paths.forEachEntry((path, methods) -> {
            if (path.startsWith("/api/admin/")) {
                methods.forEachEntry((method, operation) -> assertThat(
                        // Un jeton qui prétend encore au rôle ne suffit pas : le compte doit être staff.
                        call(ordinary, HttpMethod.valueOf(method.toUpperCase()), path.replaceAll("\\{[^}]+}", UUID.randomUUID().toString()), null))
                        .as(method + " " + path)
                        .hasStatus(HttpStatus.FORBIDDEN));
            }
        });
        assertThat(call(staff, HttpMethod.GET, "/api/admin/screens/players", null)).hasStatusOk();
    }

    @Test
    void aPromotedPlayerEntersWithTheSameToken() {
        PlayerIdentifier promoted = player();
        var token = jwt().jwt(it -> it.subject(promoted.id().toString())).authorities(new SimpleGrantedAuthority("ROLE_USER"));
        assertThat(mvc.get().uri("/api/admin/screens/players").with(token)).hasStatus(HttpStatus.FORBIDDEN);

        accounts.grantStaff(new AccountIdentifier(promoted.id()));

        assertThat(mvc.get().uri("/api/admin/screens/players").with(token)).hasStatusOk();
    }

    @Test
    void aVisitorDoesNotReadTheAdministration() {
        assertThat(mvc.get().uri("/api/admin/screens/players")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void anAccountIsFoundByEmailPseudonymOrIdentifier() throws Exception {
        String pseudonym = unique("Zelie");
        PlayerIdentifier zelie = player(pseudonym);
        player(unique("Other"));

        assertThat(found("q=" + pseudonym.substring(2).toLowerCase())).containsExactly(zelie.id().toString());
        assertThat(found("q=" + zelie.id().toString().toUpperCase() + "@Joutio.TEST")).containsExactly(zelie.id().toString());
        assertThat(found("q=" + zelie.id())).containsExactly(zelie.id().toString());
        assertThat(found("q=" + unique("nobody"))).isEmpty();
        assertThat(found("q=%25")).isEmpty();
        assertThat(found("q=" + zelie.id() + "&status=SUSPENDED")).isEmpty();
        accounts.suspend(new AccountIdentifier(zelie.id()), com.joutio.identity.valueobject.SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        assertThat(found("q=" + zelie.id() + "&status=SUSPENDED")).containsExactly(zelie.id().toString());
        assertThat(found("q=" + zelie.id() + "&status=ACTIVE")).isEmpty();
        JsonNode row = read("/api/admin/screens/players?q=" + zelie.id()).path("content").get(0);
        assertThat(row.path("player").path("pseudonym").asString()).isEqualTo(pseudonym);
        assertThat(row.path("account").path("email").asString()).isEqualTo(zelie.id() + "@joutio.test");
        // Les plus récents d'abord.
        List<Instant> created = read("/api/admin/screens/players?size=50").path("content").valueStream()
                .map(it -> Instant.parse(it.path("account").path("createdAt").asString())).toList();
        assertThat(created).isSortedAccordingTo(java.util.Comparator.reverseOrder());
    }

    @Test
    void accountsAreSortedByTheirReports() throws Exception {
        PlayerIdentifier often = player(unique("Often"));
        PlayerIdentifier once = player(unique("Once"));
        PlayerIdentifier never = player(unique("Never"));
        reports.report(player(), often, Set.of(PlayerReportReason.SPAM), null, null);
        reports.report(player(), often, Set.of(PlayerReportReason.SPAM), null, null);
        reports.report(player(), once, Set.of(PlayerReportReason.SPAM), null, null);
        await().untilAsserted(() -> assertThat(count(often)).isEqualTo(2));
        await().untilAsserted(() -> assertThat(count(once)).isEqualTo(1));

        assertThat(found("q=" + never.id() + "&reports=ANY")).isEmpty();
        assertThat(found("q=" + once.id() + "&reports=ANY")).containsExactly(once.id().toString());
        List<AccountIdentifier> ids = List.of(new AccountIdentifier(once.id()), new AccountIdentifier(often.id()));
        AccountFilter both = new AccountFilter(unique("nobody"), Set.copyOf(ids), null, Set.of(), AccountReports.ANY, false, false);
        assertThat(sorted(both, "openReports")).containsExactly(often.id(), once.id());
        assertThat(sorted(both, "lastReportedAt")).containsExactly(once.id(), often.id());
    }

    @Test
    void aDeletedAccountIsReadWithoutProfile() throws Exception {
        PlayerIdentifier gone = player(unique("Gone"));
        accounts.delete(new AccountIdentifier(gone.id()));
        await().until(() -> players.find(gone).isEmpty());

        JsonNode dossier = read("/api/admin/screens/players/" + gone.id());
        assertThat(dossier.path("account").path("status").asString()).isEqualTo("DELETED");
        assertThat(dossier.path("account").path("email").asString()).isEqualTo("deleted-" + gone.id() + "@invalid.local");
        assertThat(dossier.path("profile").isNull()).isTrue();
        assertThat(found("q=" + gone.id() + "&status=DELETED")).containsExactly(gone.id().toString());
        assertThat(read("/api/admin/screens/players?status=DELETED&q=" + gone.id()).path("content").get(0).path("player").isNull()).isTrue();
        assertThat(call(staff, HttpMethod.GET, "/api/admin/screens/players/" + UUID.randomUUID(), null)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void theStaffDeletesAPlayerButNeitherThemselvesNorAColleague() throws Exception {
        PlayerIdentifier target = player(unique("Target"));
        PlayerIdentifier colleague = player(unique("Colleague"));
        accounts.grantStaff(new AccountIdentifier(colleague.id()));
        assertThat(actions(target)).contains("SUSPEND", "DELETE");
        assertThat(actions(colleague)).contains("SUSPEND").doesNotContain("DELETE");
        assertThat(actions(staff)).doesNotContain("SUSPEND", "DELETE");

        assertThat(call(staff, HttpMethod.DELETE, "/api/admin/users/" + colleague.id(), null)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(call(staff, HttpMethod.DELETE, "/api/admin/users/" + staff.id(), null)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(suspend(staff, "{\"reason\":\"SPAM\",\"note\":null,\"durationHours\":48}")).hasStatus(HttpStatus.FORBIDDEN);

        assertThat(call(staff, HttpMethod.DELETE, "/api/admin/users/" + target.id(), null)).hasStatus(HttpStatus.NO_CONTENT);
        await().until(() -> players.find(target).isEmpty());
        assertThat(read("/api/admin/screens/players/" + target.id()).path("account").path("status").asString()).isEqualTo("DELETED");
        assertThat(actions(target)).doesNotContain("DELETE");
    }

    @Test
    void theDossierJoinsTheRightsTheProfileAndTheReceivedReports() throws Exception {
        PlayerIdentifier ada = player(unique("Ada"));
        PlayerIdentifier bob = player(unique("Bob"));
        assertThat(call(staff, HttpMethod.PUT, "/api/admin/users/" + ada.id() + "/premium", "{\"durationDays\":30}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        reports.report(bob, ada, Set.of(PlayerReportReason.CHEATING), "triche", null);
        await().untilAsserted(() -> assertThat(count(ada)).isEqualTo(1));

        JsonNode dossier = read("/api/admin/screens/players/" + ada.id());
        assertThat(dossier.path("account").path("openReports").asInt()).isEqualTo(1);
        assertThat(dossier.path("account").path("protectedAccount").asBoolean()).isFalse();
        assertThat(dossier.path("currentSuspension").isNull()).isTrue();
        assertThat(dossier.path("openReports").asInt()).isEqualTo(1);
        assertThat(dossier.path("currentPremium").path("source").asString()).isEqualTo("MANUAL");
        assertThat(dossier.path("currentPremium").path("grantedBy").asString()).isEqualTo(staff.id().toString());
        assertThat(Duration.between(instant(dossier.path("currentPremium"), "grantedAt"), instant(dossier.path("currentPremium"), "premiumUntil")))
                .isEqualTo(Duration.ofDays(30));
        assertThat(dossier.path("profile").path("player").path("playerId").asString()).isEqualTo(ada.id().toString());
        JsonNode received = dossier.path("latestReports").get(0);
        assertThat(received.path("reporter").path("playerId").asString()).isEqualTo(bob.id().toString());
        assertThat(received.path("report").path("targetUserId").asString()).isEqualTo(ada.id().toString());
        assertThat(received.path("report").path("comment").asString()).isEqualTo("triche");
        assertThat(received.path("report").path("context").asString()).isEqualTo("PROFILE");
        assertThat(received.path("report").path("snapshot").asString()).startsWith("Ada");
        assertThat(received.path("report").path("status").asString()).isEqualTo("OPEN");
        assertThat(call(staff, HttpMethod.PUT, "/api/admin/user-report-threads/" + received.path("report").path("threadId").asString()
                + "/reports/" + received.path("report").path("reportId").asString() + "/resolution", "{\"resolution\":\"DISMISSED\",\"note\":null}"))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(call(staff, HttpMethod.PUT, "/api/admin/users/" + ada.id() + "/premium/revocation", "{\"note\":null}")).hasStatus(HttpStatus.NO_CONTENT);
        JsonNode revoked = read("/api/admin/screens/players/" + ada.id());
        assertThat(revoked.path("currentPremium").isNull()).isTrue();
        assertThat(revoked.path("premiums").get(0).path("revokedBy").asString()).isEqualTo(staff.id().toString());
    }

    @Test
    void aSuspensionLastsItsHoursOrHasNoEnd() throws Exception {
        PlayerIdentifier timed = player();
        PlayerIdentifier endless = player();
        assertThat(suspend(timed, "{\"reason\":\"SPAM\",\"note\":\"  \",\"durationHours\":48}")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(suspend(endless, "{\"reason\":\"SPAM\",\"note\":\"vu\",\"durationHours\":null}")).hasStatus(HttpStatus.NO_CONTENT);

        JsonNode suspension = read("/api/admin/screens/players/" + timed.id()).path("currentSuspension");
        assertThat(Duration.between(instant(suspension, "suspendedAt"), instant(suspension, "suspendedUntil"))).isEqualTo(Duration.ofHours(48));
        assertThat(suspension.path("note").isNull()).isTrue();
        assertThat(suspension.path("suspendedBy").asString()).isEqualTo(staff.id().toString());
        JsonNode dossier = read("/api/admin/screens/players/" + endless.id());
        assertThat(dossier.path("currentSuspension").path("suspendedUntil").isNull()).isTrue();
        assertThat(dossier.path("currentSuspension").path("note").asString()).isEqualTo("vu");
        assertThat(dossier.path("account").path("status").asString()).isEqualTo("SUSPENDED");

        assertThat(call(staff, HttpMethod.PUT, "/api/admin/users/" + timed.id() + "/reinstatement", "{\"note\":\"erreur\"}"))
                .hasStatus(HttpStatus.NO_CONTENT);
        JsonNode reinstated = read("/api/admin/screens/players/" + timed.id());
        assertThat(reinstated.path("currentSuspension").isNull()).isTrue();
        assertThat(reinstated.path("suspensions").get(0).path("reinstatementReason").asString()).isEqualTo("MANUAL");
        assertThat(reinstated.path("suspensions").get(0).path("reinstatedBy").asString()).isEqualTo(staff.id().toString());
        assertThat(reinstated.path("suspensions").get(0).path("reinstatementNote").asString()).isEqualTo("erreur");
        assertThat(suspend(new PlayerIdentifier(AccountIdentifier.SYSTEM.id()), "{\"reason\":\"SPAM\",\"note\":null,\"durationHours\":null}"))
                .hasStatus(HttpStatus.FORBIDDEN).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:identity:systemAccountProtected");
    }

    @Test
    void suspendingFromTheAdministrationSignsThePlayerOut() {
        PlayerIdentifier ada = player();
        jdbc.sql("insert into oauth2_authorization (id, registered_client_id, principal_name, authorization_grant_type) values (?, 'mobile', ?, 'authorization_code')")
                .params(UUID.randomUUID().toString(), ada.id().toString()).update();

        assertThat(suspend(ada, "{\"reason\":\"CHEATING\",\"note\":null,\"durationHours\":null}")).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(jdbc.sql("select count(*) from oauth2_authorization where principal_name = ?").param(ada.id().toString()).query(Long.class).single())
                .isZero();
        assertThat(get(ada, "home")).hasStatus(HttpStatus.FORBIDDEN).bodyJson().extractingPath("$.suspensionReason").isEqualTo("CHEATING");
    }

    private MvcTestResult suspend(PlayerIdentifier target, String body) {
        return call(staff, HttpMethod.PUT, "/api/admin/users/" + target.id() + "/suspension", body);
    }

    /** Avec le rôle d'administrateur au jeton, comme en a un compte staff. */
    private MvcTestResult call(PlayerIdentifier me, HttpMethod method, String uri, String body) {
        var request = mvc.method(method).uri(java.net.URI.create(uri.replace("@", "%40")))
                .with(jwt().jwt(it -> it.subject(me.id().toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN")));
        if (body != null) {
            request = request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return request.exchange();
    }

    private JsonNode read(String uri) throws UnsupportedEncodingException {
        MvcTestResult result = call(staff, HttpMethod.GET, uri, null);
        assertThat(result).hasStatusOk();
        return json.readTree(result.getResponse().getContentAsString());
    }

    private List<String> found(String query) throws UnsupportedEncodingException {
        return read("/api/admin/screens/players?" + query).path("content").valueStream()
                .map(it -> it.path("account").path("userId").asString()).toList();
    }

    private List<UUID> sorted(AccountFilter filter, String property) {
        return accounts.search(filter, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, property)))
                .map(it -> it.getId().id()).getContent();
    }

    private List<String> actions(PlayerIdentifier player) throws Exception {
        return read("/api/admin/screens/players/" + player.id()).path("actions").valueStream().map(JsonNode::asString).toList();
    }

    private int count(PlayerIdentifier player) {
        return accounts.find(new AccountIdentifier(player.id())).orElseThrow().getTotalReports();
    }

    private static Instant instant(JsonNode node, String field) {
        return Instant.parse(node.path(field).asString());
    }

    private static String unique(String name) {
        return name + "_" + UUID.randomUUID().toString().substring(0, 6);
    }
}
