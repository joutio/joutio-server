package com.joutio.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.SuspensionReason;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.util.UriComponentsBuilder;

/** Se connecter pour de vrai : du code reçu par e-mail au jeton accepté par l'API. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SignInControllerTests {

    @Autowired MockMvcTester mvc;
    @Autowired AccountService accounts;
    @Autowired JdbcClient jdbc;

    final String email = UUID.randomUUID() + "@load.joutio.test";

    MvcTestResult post(String path, Map<String, ?> body) {
        return mvc.post().uri(path).contentType(MediaType.APPLICATION_JSON).content(json(body)).exchange();
    }

    MvcTestResult put(String path, Map<String, ?> body) {
        return mvc.put().uri(path).contentType(MediaType.APPLICATION_JSON).content(json(body)).exchange();
    }

    static String json(Map<String, ?> body) {
        return tools.jackson.databind.json.JsonMapper.shared().writeValueAsString(body);
    }

    static <T> T read(MvcTestResult result, String path) {
        try {
            return JsonPath.read(result.getResponse().getContentAsString(), path);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    MvcTestResult withCode(String channel) {
        assertThat(post("/api/auth/" + channel + "/request-login-code", Map.of("email", email))).hasStatus(HttpStatus.ACCEPTED);
        return post("/api/auth/" + channel + "/login-with-code", Map.of("email", email, "code", "424242"));
    }

    MvcTestResult enter(String channel) {
        String signIn = "/api/auth/" + channel + "/sign-ins/" + read(withCode(channel), "$.signInId");
        put(signIn + "/birth-date", Map.of("birthDate", "1990-06-15"));
        return put(signIn + "/terms", Map.of("version", "2026-11-15"));
    }

    MvcTestResult renew(String client, String refreshToken) {
        return mvc.post().uri("/oauth2/token").param("grant_type", "refresh_token").param("client_id", client).param("refresh_token", refreshToken).exchange();
    }

    @Test
    void aNewPlayerGivesTheirBirthDateThenAcceptsTheTerms() {
        MvcTestResult first = withCode("mobile");
        assertThat(first).hasStatusOk().bodyJson().extractingPath("$.actions").asArray().containsExactly("BIRTH_DATE", "TERMS");
        String signIn = "/api/auth/mobile/sign-ins/" + read(first, "$.signInId");
        assertThat(put(signIn + "/birth-date", Map.of("birthDate", "2020-01-01"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(signIn + "/birth-date", Map.of("birthDate", "1990-06-15"))).hasStatusOk().bodyJson().extractingPath("$.actions").asArray().containsExactly("TERMS");
        assertThat(put(signIn + "/terms", Map.of("version", "2020-01-01"))).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.context.termsVersion").isEqualTo("2026-11-15");
        MvcTestResult last = put(signIn + "/terms", Map.of("version", "2026-11-15"));
        assertThat(last).hasStatusOk().bodyJson().extractingPath("$.status").isEqualTo("GRANTED");
        assertThat(mvc.get().uri(signIn).exchange()).hasStatus(HttpStatus.NOT_FOUND);
        System.out.println("JETON " + new String(Base64.getUrlDecoder().decode(((String) read(last, "$.tokens.accessToken")).split("\\.")[1])));
        String token = read(last, "$.tokens.accessToken");
        assertThat(mvc.put().uri("/api/me/blocks/{p}", UUID.randomUUID()).header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange()).hasStatus(HttpStatus.NO_CONTENT);
        MvcTestResult renewed = renew("mobile", read(last, "$.tokens.refreshToken"));
        assertThat(renewed).hasStatusOk();
        assertThat(renew("mobile", read(last, "$.tokens.refreshToken"))).hasStatus(HttpStatus.BAD_REQUEST);
        System.out.println("RENOUVELÉ " + json(read(renewed, "$")));
    }

    @Test
    void newTermsStopTheRenewalUntilTheyAreAccepted() {
        MvcTestResult entered = enter("mobile");
        String refresh = read(entered, "$.tokens.refreshToken");
        jdbc.sql("update account set terms_version = '2020-01-01' where email = ?").param(email).update();
        assertThat(renew("mobile", refresh)).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.error").isEqualTo("interaction_required");
        assertThat(post("/api/auth/mobile/resume", Map.of("refreshToken", refresh))).hasStatusOk().bodyJson().extractingPath("$.actions").asArray().containsExactly("TERMS");
        assertThat(post("/api/auth/mobile/resume", Map.of("refreshToken", refresh))).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void theWebObtainsItsTokensFromItsSession() throws Exception {
        Browser browser = new Browser();
        String signIn = "/api/auth/web/sign-ins/" + read(withCode("web"), "$.signInId");
        put(signIn + "/birth-date", Map.of("birthDate", "1990-06-15"));
        MvcTestResult last = browser.send(mvc.put().uri(signIn + "/terms").contentType(MediaType.APPLICATION_JSON).content(json(Map.of("version", "2026-11-15"))));
        assertThat(last).hasStatusOk().bodyJson().extractingPath("$.tokens").isNull();
        String verifier = "v".repeat(64);
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        URI authorize = UriComponentsBuilder.fromPath("/oauth2/authorize").queryParam("response_type", "code").queryParam("client_id", "web")
                .queryParam("redirect_uri", "http://localhost:5175/callback").queryParam("scope", "openid profile email").queryParam("state", "s")
                .queryParam("code_challenge", challenge).queryParam("code_challenge_method", "S256").build().encode().toUri();
        MvcTestResult redirect = browser.send(mvc.get().uri(authorize).accept(MediaType.TEXT_HTML));
        System.out.println("AUTORISÉ " + redirect.getResponse().getStatus() + " " + redirect.getResponse().getRedirectedUrl());
        String code = UriComponentsBuilder.fromUriString(redirect.getResponse().getRedirectedUrl()).build().getQueryParams().getFirst("code");
        MvcTestResult tokens = mvc.post().uri("/oauth2/token").param("grant_type", "authorization_code").param("client_id", "web").param("code", code)
                .param("redirect_uri", "http://localhost:5175/callback").param("code_verifier", verifier).exchange();
        assertThat(tokens).hasStatusOk();
        System.out.println("WEB " + json(read(tokens, "$")));
        assertThat(mvc.get().uri("/userinfo").header(HttpHeaders.AUTHORIZATION, "Bearer " + read(tokens, "$.access_token")).exchange())
                .hasStatusOk().bodyJson().extractingPath("$.sub").isEqualTo(read(last, "$.userId"));
        assertThat(renew("web", read(tokens, "$.refresh_token"))).hasStatusOk();
        assertThat(mvc.get().uri(authorize).accept(MediaType.TEXT_HTML).exchange().getResponse().getRedirectedUrl()).isEqualTo("http://localhost:5175/login");
        assertThat(browser.send(mvc.post().uri("/api/auth/web/resume"))).hasStatusOk();
        assertThat(mvc.post().uri("/api/auth/web/resume").exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void aSuspendedAccountDoesNotEnterAndItsTokensDie() {
        MvcTestResult entered = enter("mobile");
        AccountIdentifier account = new AccountIdentifier(UUID.fromString(read(entered, "$.userId")));
        accounts.suspend(account, SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        assertThat(renew("mobile", read(entered, "$.tokens.refreshToken"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(withCode("mobile")).hasStatus(HttpStatus.FORBIDDEN).bodyJson().extractingPath("$.suspensionReason").isEqualTo("SPAM");
    }

    @Test
    void onlyTheStaffReachesTheAdministration() {
        MvcTestResult entered = enter("mobile");
        assertThat(administration(read(entered, "$.tokens.accessToken"))).hasStatus(HttpStatus.FORBIDDEN);
        accounts.grantStaff(new AccountIdentifier(UUID.fromString(read(entered, "$.userId"))));
        assertThat(administration(read(renew("mobile", read(entered, "$.tokens.refreshToken")), "$.access_token"))).hasStatus(HttpStatus.NOT_FOUND);
    }

    MvcTestResult administration(String token) {
        return mvc.get().uri("/api/admin/nothing").header(HttpHeaders.AUTHORIZATION, "Bearer " + token).exchange();
    }

    @Test
    void aDeletedAccountsTokensDie() {
        MvcTestResult entered = enter("mobile");
        String token = read(entered, "$.tokens.accessToken");
        accounts.delete(new AccountIdentifier(UUID.fromString(read(entered, "$.userId"))));
        assertThat(renew("mobile", read(entered, "$.tokens.refreshToken"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(administration(token)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void aSignInOfAnotherChannelIsNotFound() {
        String id = read(withCode("mobile"), "$.signInId");
        assertThat(mvc.get().uri("/api/auth/web/sign-ins/" + id).exchange()).hasStatus(HttpStatus.NOT_FOUND);
    }
}
