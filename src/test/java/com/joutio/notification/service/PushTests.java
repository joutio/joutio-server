package com.joutio.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeExpired;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeReminded;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.service.ChallengeService;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.notification.valueobject.PushPlatform;
import com.joutio.notification.valueobject.PushToken;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.shared.problem.Problem;
import com.joutio.topic.identifier.TopicIdentifier;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.moments.DayHasPassed;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** L'envoi mobile face à un faux Expo. L'horloge est arrêtée : chaque test lance lui-même les passages d'envoi. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "spring.modulith.moments.enabled=false")
class PushTests {

    record Call(String path, String authorization, String body) {}

    static final List<Call> CALLS = new CopyOnWriteArrayList<>();
    static volatile int status;
    static volatile String ticket;
    static volatile String receipt;
    static HttpServer expo;

    @Autowired ExpoService sender;
    @Autowired PushMessageService messages;
    @Autowired PushDeviceService devices;
    @Autowired NotificationService notifications;
    @Autowired NotificationPreferencesService preferences;
    @Autowired ChallengeService challenges;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired ApplicationEventPublisher events;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient jdbc;
    @Autowired JsonMapper json;

    PlayerIdentifier ada;
    PlayerIdentifier bob;
    TopicIdentifier topic;
    String token;

    @DynamicPropertySource
    static void fakeExpo(DynamicPropertyRegistry properties) throws IOException {
        expo = HttpServer.create(new InetSocketAddress(0), 0);
        expo.createContext("/", call -> {
            String body = new String(call.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            CALLS.add(new Call(call.getRequestURI().getPath(), call.getRequestHeaders().getFirst("Authorization"), body));
            byte[] answer = (call.getRequestURI().getPath().endsWith("/send") ? tickets(body) : receipts(body)).getBytes(StandardCharsets.UTF_8);
            call.getResponseHeaders().add("Content-Type", "application/json");
            call.sendResponseHeaders(status, answer.length);
            call.getResponseBody().write(answer);
            call.close();
        });
        expo.start();
        properties.add("joutio.push.expo.enabled", () -> "true");
        properties.add("joutio.push.expo.access-token", () -> "secret");
        properties.add("joutio.push.expo.base-url", () -> "http://localhost:" + expo.getAddress().getPort() + "/push");
    }

    static String tickets(String body) {
        int sent = body.split("\"to\"", -1).length - 1;
        return "{\"data\":[" + String.join(",", java.util.Collections.nCopies(sent, ticket)) + "]}";
    }

    static String receipts(String body) {
        var ids = java.util.regex.Pattern.compile("\"(ticket-[^\"]*)\"").matcher(body);
        List<String> found = new java.util.ArrayList<>();
        while (ids.find()) {
            if (receipt != null) {
                found.add("\"" + ids.group(1) + "\":" + receipt);
            }
        }
        return "{\"data\":{" + String.join(",", found) + "}}";
    }

    @AfterAll
    static void stop() {
        expo.stop(0);
    }

    @BeforeEach
    void aPhoneAndAnInvitationToCome() {
        jdbc.sql("delete from push_message").update();
        CALLS.clear();
        status = 200;
        ticket = "{\"status\":\"ok\",\"id\":\"ticket-1\"}";
        receipt = "{\"status\":\"ok\"}";
        ada = player();
        bob = player();
        topic = topic(ada);
        token = "ExpoPushToken[" + bob.id() + "]";
        devices.register(bob, installation(bob), new PushToken(token), PushPlatform.ANDROID);
    }

    @Test
    void aChallengeIsPushedWithTheFieldsTheAppReads() {
        ChallengeIdentifier challenge = challenge();
        sender.deliver();

        assertThat(CALLS).singleElement().satisfies(call -> {
            assertThat(call.path()).isEqualTo("/push/send");
            assertThat(call.authorization()).isEqualTo("Bearer secret");
            JsonNode message = json.readTree(call.body()).get(0);
            assertThat(message.path("to").asString()).isEqualTo(token);
            assertThat(message.path("title").asString()).isEqualTo("Joutio");
            assertThat(message.path("body").asString()).isEqualTo("Tu as reçu un nouveau défi.");
            assertThat(message.path("sound").asString()).isEqualTo("default");
            assertThat(message.path("priority").asString()).isEqualTo("high");
            assertThat(message.path("channelId").asString()).isEqualTo("challenges");
            assertThat(message.path("ttl").asLong()).isBetween(3500L, 3600L);
            assertThat(message.at("/data/userId").asString()).isEqualTo(bob.id().toString());
            assertThat(message.at("/data/type").asString()).isEqualTo("CHALLENGE_RECEIVED");
            assertThat(message.at("/data/sourceId").asString()).isEqualTo(challenge.id().toString());
            assertThat(message.at("/data/gameId").isNull()).isTrue();
            assertThat(message.at("/data/expiresAt").asString()).isNotBlank();
            assertThat(message.at("/data/notificationId").asString()).isNotBlank();
        });
        assertThat(state()).isEqualTo("SENT");
    }

    @Test
    void aNewPlayerIsPushedToTheStaff() {
        accounts.grantStaff(new AccountIdentifier(bob.id()));
        PlayerIdentifier cleo = player();
        awaitReactions();
        sender.deliver();

        assertThat(CALLS).singleElement().satisfies(call -> {
            JsonNode message = json.readTree(call.body()).get(0);
            assertThat(message.path("to").asString()).isEqualTo(token);
            assertThat(message.path("body").asString()).isEqualTo("Un nouveau joueur vient de s'inscrire.");
            assertThat(message.at("/data/type").asString()).isEqualTo("PLAYER_REGISTERED");
            assertThat(message.at("/data/sourceId").asString()).isEqualTo(cleo.id().toString());
        });
        // Resté du staff, il recevrait l'inscription des joueurs des autres tests.
        accounts.revokeStaff(new AccountIdentifier(bob.id()));
    }

    @Test
    void theReceiptIsReadFifteenMinutesLater() {
        challenge();
        sender.deliver();
        sender.deliver();
        assertThat(CALLS).hasSize(1);
        assertThat(jdbc.sql("select due_at > now() + interval '14 minutes' from push_message").query(Boolean.class).single()).isTrue();

        due();
        sender.deliver();

        assertThat(CALLS).extracting(Call::path).containsExactly("/push/send", "/push/getReceipts");
        assertThat(state()).isEqualTo("DELIVERED");
    }

    @Test
    void aMissingReceiptIsAskedAgain() {
        challenge();
        sender.deliver();
        receipt = null;
        due();
        sender.deliver();

        assertThat(state()).isEqualTo("SENT");
    }

    @Test
    void aFailedPushIsSentLater() {
        challenge();
        status = 503;
        sender.deliver();
        assertThat(state()).isEqualTo("PENDING");
        assertThat(jdbc.sql("select due_at between now() + interval '3 seconds' and now() + interval '6 seconds' from push_message")
                .query(Boolean.class).single()).isTrue();

        status = 200;
        due();
        sender.deliver();

        assertThat(state()).isEqualTo("SENT");
    }

    @Test
    void afterFiveAttemptsThePushIsGivenUp() {
        challenge();
        status = 429;
        for (int attempt = 0; attempt < 6; attempt++) {
            due();
            sender.deliver();
        }
        assertThat(CALLS).hasSize(5);
        assertThat(state()).isEqualTo("FAILED");
    }

    @Test
    void aRefusedRequestIsNotTriedAgain() {
        challenge();
        status = 401;
        sender.deliver();

        assertThat(state()).isEqualTo("FAILED");
    }

    @Test
    void anUnregisteredDeviceIsRemoved() {
        challenge();
        ticket = "{\"status\":\"error\",\"message\":\"gone\",\"details\":{\"error\":\"DeviceNotRegistered\"}}";
        sender.deliver();

        assertThat(state()).isEqualTo("FAILED");
        assertThat(devices.of(bob)).isEmpty();
    }

    @Test
    void aPushTakenAndForgottenIsSentAgain() {
        challenge();
        assertThat(messages.take(50, Duration.ofSeconds(60))).hasSize(1);
        sender.deliver();
        assertThat(CALLS).isEmpty();

        due();
        sender.deliver();

        assertThat(CALLS).hasSize(1);
    }

    @Test
    void aPushForgottenFiveTimesIsGivenUp() {
        challenge();
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(messages.take(50, Duration.ofSeconds(60))).hasSize(1);
            due();
        }
        sender.deliver();

        assertThat(CALLS).isEmpty();
        assertThat(state()).isEqualTo("FAILED");
    }

    @Test
    void anUnregisteredDeviceInAReceiptIsRemovedEvenAfterTheDeadline() {
        challenge();
        sender.deliver();
        receipt = "{\"status\":\"error\",\"details\":{\"error\":\"DeviceNotRegistered\"}}";
        jdbc.sql("update push_message set expires_at = now() - interval '1 second'").update();
        due();
        sender.deliver();

        assertThat(state()).isEqualTo("FAILED");
        assertThat(devices.of(bob)).isEmpty();
    }

    @Test
    void aRematchHasItsOwnWords() {
        ChallengeIdentifier challenge = challenge();
        jdbc.sql("delete from push_message").update();
        transactions.executeWithoutResult(it -> events.publishEvent(new ChallengeReminded(challenge, ada, bob, topic,
                new GameIdentifier(UUID.randomUUID()), Instant.now().plusSeconds(60), Instant.now().plusSeconds(1))));
        awaitReactions();
        sender.deliver();

        assertThat(CALLS).singleElement().satisfies(call -> assertThat(call.body()).contains("Ton adversaire te propose une revanche."));
    }

    @Test
    void anExpiredNotificationIsNotPushed() {
        ChallengeIdentifier challenge = challenge();
        transactions.executeWithoutResult(it -> events.publishEvent(new ChallengeExpired(challenge, ada, bob)));
        awaitReactions();
        sender.deliver();

        assertThat(CALLS).isEmpty();
        assertThat(state()).isEqualTo("FAILED");
    }

    @Test
    void aCancelledInvitationIsNotPushed() {
        ChallengeIdentifier challenge = challenge();
        challenges.cancel(challenge, ada);
        awaitReactions();
        sender.deliver();

        assertThat(CALLS).isEmpty();
    }

    @Test
    void aCategoryDisabledMeanwhileStopsThePush() {
        challenge();
        preferences.disable(bob, NotificationCategory.ROOM);
        sender.deliver();

        assertThat(CALLS).isEmpty();
        assertThat(state()).isEqualTo("FAILED");
    }

    @Test
    void aChangedTokenStopsThePush() {
        challenge();
        devices.register(bob, installation(bob), new PushToken("ExpoPushToken[another-" + bob.id() + "]"), PushPlatform.ANDROID);
        sender.deliver();

        assertThat(CALLS).isEmpty();
    }

    @Test
    void aPhoneBelongsToItsLastPlayer() {
        devices.register(ada, installation(bob), new PushToken(token), PushPlatform.ANDROID);
        assertThat(devices.of(bob)).isEmpty();
        assertThat(devices.of(ada)).hasSize(1);

        devices.register(bob, "installation-reinstalled-" + bob.id().toString().substring(0, 8), new PushToken(token), PushPlatform.IOS);
        assertThat(devices.of(ada)).isEmpty();
        assertThat(devices.of(bob)).hasSize(1);

        challenge();
        devices.unregister(ada, "installation-reinstalled-" + bob.id().toString().substring(0, 8));
        assertThat(devices.of(bob)).hasSize(1);
        devices.unregister(bob, "installation-reinstalled-" + bob.id().toString().substring(0, 8));
        sender.deliver();
        assertThat(CALLS).isEmpty();
    }

    @Test
    void registeringTwiceChangesNothing() {
        var first = devices.of(bob).getFirst();
        devices.register(bob, installation(bob), new PushToken(token), PushPlatform.ANDROID);

        assertThat(devices.of(bob)).singleElement().satisfies(it -> assertThat(it.getVersion()).isEqualTo(first.getVersion()));
    }

    @Test
    void aSuspendedPlayerLosesTheirPhones() {
        accounts.suspend(new AccountIdentifier(bob.id()), SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        awaitReactions();

        assertThat(devices.of(bob)).isEmpty();
    }

    @Test
    void aPushTokenComesFromExpo() {
        assertThatThrownBy(() -> new PushToken("abc")).isInstanceOfSatisfying(Problem.class,
                it -> assertThat(it.getBody().getType()).hasToString("urn:joutio:notification:invalidPushToken"));
        assertThatThrownBy(() -> new PushToken("ExpoPushToken[" + "a".repeat(255) + "]")).isInstanceOf(Problem.class);
    }

    @Test
    void theClockSendsWhatIsDueEveryOtherSecond() {
        challenge();
        events.publishEvent(SecondHasPassed.of(LocalDateTime.of(2026, 1, 1, 10, 0, 1)));
        events.publishEvent(SecondHasPassed.of(LocalDateTime.of(2026, 1, 1, 10, 0, 2)));

        await().untilAsserted(() -> assertThat(CALLS).hasSize(1));
    }

    @Test
    void oldMessagesAreErasedAfterAWeek() {
        challenge();
        jdbc.sql("update push_message set created_at = now() - interval '8 days'").update();
        events.publishEvent(DayHasPassed.of(java.time.LocalDate.now()));

        assertThat(jdbc.sql("select count(*) from push_message").query(Integer.class).single()).isZero();
    }

    ChallengeIdentifier challenge() {
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        awaitReactions();
        return challenge;
    }

    static String installation(PlayerIdentifier player) {
        return "installation-" + player.id();
    }

    String state() {
        return jdbc.sql("select status from push_message").query(String.class).single();
    }

    void due() {
        jdbc.sql("update push_message set due_at = now() - interval '1 second'").update();
    }

    void awaitReactions() {
        await().until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Integer.class).single() == 0);
    }

    PlayerIdentifier player() {
        AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
        accounts.register(id, new Email(id.id() + "@joutio.test"), null);
        PlayerIdentifier player = new PlayerIdentifier(id.id());
        await().until(() -> players.find(player).isPresent());
        return player;
    }

    TopicIdentifier topic(PlayerIdentifier creator) {
        TopicIdentifier id = new TopicIdentifier(UUID.randomUUID());
        jdbc.sql("insert into topic (id, creator, category, search_text, official, closed, updated_by, status, plays, created_at, updated_at, version) values (?, ?, 'HISTORY', '', false, false, gen_random_uuid(), 'PUBLISHED', 0, now(), now(), 0)").params(id.id(), creator.id()).update();
        jdbc.sql("insert into topic_names (topic_id, language, name) values (?, 'FR', 'Histoire')").param(id.id()).update();
        return id;
    }
}
