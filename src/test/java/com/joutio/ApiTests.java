package com.joutio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.SuspensionReason;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Les réponses HTTP communes à toutes les routes : le compte, le refus d'une règle, une adresse invalide. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ApiTests {

    @Autowired MockMvcTester mvc;
    @Autowired AccountService accounts;

    final UUID ada = UUID.randomUUID();
    final UUID bob = UUID.randomUUID();

    @BeforeEach
    void register() {
        accounts.register(new AccountIdentifier(ada), new Email(ada + "@joutio.test"), null);
    }

    MvcTestResult block(UUID me, Object player) {
        return mvc.put().uri("/api/me/blocks/{player}", player).with(jwt().jwt(it -> it.subject(me.toString()))).exchange();
    }

    @Test
    void anActionAnswersNoContentEvenWhenRepeated() {
        assertThat(block(ada, bob)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(block(ada, bob)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void aRefusedRuleKeepsItsType() {
        assertThat(block(ada, ada)).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:player:blockSelf");
    }

    @Test
    void anInvalidIdentifierIsABadRequest() {
        assertThat(block(ada, "pas-un-uuid")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void anUnknownAccountIsUnauthorized() {
        assertThat(block(bob, ada)).hasStatus(HttpStatus.UNAUTHORIZED).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:authentification:unknownUser");
    }

    @Test
    void aSuspendedAccountIsForbiddenAndLearnsWhy() {
        accounts.suspend(new AccountIdentifier(ada), SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        assertThat(block(ada, bob)).hasStatus(HttpStatus.FORBIDDEN).bodyJson().extractingPath("$.suspensionReason").isEqualTo("SPAM");
    }

    @Test
    void anAnonymousCallIsUnauthorized() {
        assertThat(mvc.put().uri("/api/me/blocks/{player}", bob).exchange()).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    MvcTestResult preflight(String origin) {
        return mvc.options().uri("/api/me/blocks/{player}", bob)
                .header(HttpHeaders.ORIGIN, origin).header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PUT").exchange();
    }

    @Test
    void onlyTheWebCallsTheApiFromABrowser() {
        assertThat(preflight("http://localhost:5175")).hasStatusOk().hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5175");
        assertThat(preflight("https://ailleurs.test")).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void theMobileAppOpensTheSocketWithAnyOrigin() {
        // Sans demande de montée en WebSocket, 400 : la requête a passé le filtre CORS, qui répondrait 403.
        assertThat(mvc.get().uri("/ws").header(HttpHeaders.ORIGIN, "https://api.joutio.test")).hasStatus(HttpStatus.BAD_REQUEST);
    }
}
