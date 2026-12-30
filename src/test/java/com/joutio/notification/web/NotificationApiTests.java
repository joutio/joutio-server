package com.joutio.notification.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
import com.joutio.player.service.PlayerService;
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
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Les routes de la boîte, des préférences et des appareils, et l'écran des notifications. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class NotificationApiTests {

    @Autowired MockMvcTester mvc;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired FollowService follows;
    @Autowired JdbcClient jdbc;

    PlayerIdentifier ada;
    PlayerIdentifier bob;

    @BeforeEach
    void bobIsFollowed() {
        ada = player();
        bob = player();
        follows.follow(ada, bob);
        await().until(() -> jdbc.sql("select count(*) from notification where recipient = ?").param(bob.id()).query(Integer.class).single() == 1);
    }

    @Test
    void theScreenCountsTheUnreadAndShowsTheActor() {
        MvcTestResult screen = call(bob, HttpMethod.GET, "/api/screens/notifications", null);

        assertThat(screen).hasStatusOk().bodyJson().extractingPath("$.unread").isEqualTo(1);
        assertThat(screen).bodyJson().extractingPath("$.notifications.content[0].type").isEqualTo("FOLLOW");
        assertThat(screen).bodyJson().extractingPath("$.notifications.content[0].actor.playerId").isEqualTo(ada.id().toString());
        assertThat(screen).bodyJson().extractingPath("$.notifications.content[0].read").isEqualTo(false);
    }

    @Test
    void onlyTheRecipientActsOnANotification() {
        UUID id = jdbc.sql("select id from notification where recipient = ?").param(bob.id()).query(UUID.class).single();

        assertThat(call(ada, HttpMethod.PUT, "/api/me/notifications/" + id + "/read", null))
                .hasStatus(HttpStatus.FORBIDDEN).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:notification:notRecipient");
        assertThat(call(bob, HttpMethod.PUT, "/api/me/notifications/" + id + "/read", null)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(call(bob, HttpMethod.PUT, "/api/me/notifications/read", null)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(call(bob, HttpMethod.DELETE, "/api/me/notifications/" + id, null)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(call(bob, HttpMethod.DELETE, "/api/me/notifications/" + id, null)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(call(bob, HttpMethod.DELETE, "/api/me/notifications", null)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void theAccountCategoryIsMandatory() {
        assertThat(call(bob, HttpMethod.DELETE, "/api/me/notification-categories/ACCOUNT", null))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:notification:mandatoryCategory");
        assertThat(call(bob, HttpMethod.DELETE, "/api/me/notification-categories/FOLLOW", null)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(call(bob, HttpMethod.PUT, "/api/me/notification-categories/FOLLOW", null)).hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void aPushDeviceIsRegisteredAndForgotten() {
        String device = "/api/me/push-devices/installation-" + bob.id();
        String body = "{\"token\":\"ExpoPushToken[%s]\",\"platform\":\"IOS\"}".formatted(bob.id());

        assertThat(call(bob, HttpMethod.PUT, device, body)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(call(bob, HttpMethod.PUT, device, "{\"token\":\"abc\",\"platform\":\"IOS\"}"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.type").isEqualTo("urn:joutio:notification:invalidPushToken");
        assertThat(call(bob, HttpMethod.PUT, "/api/me/push-devices/short", body)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(call(bob, HttpMethod.DELETE, device, null)).hasStatus(HttpStatus.NO_CONTENT);
    }

    MvcTestResult call(PlayerIdentifier me, HttpMethod method, String uri, String body) {
        var request = mvc.method(method).uri(uri).with(jwt().jwt(it -> it.subject(me.id().toString())));
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return request.exchange();
    }

    PlayerIdentifier player() {
        AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
        accounts.register(id, new Email(id.id() + "@joutio.test"), null);
        PlayerIdentifier player = new PlayerIdentifier(id.id());
        await().until(() -> players.find(player).isPresent());
        return player;
    }
}
