package com.joutio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import com.joutio.game.GameFixtures;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameResultService;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.media.MinioTestcontainersConfiguration;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.presence.service.VisitService;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/** Deux instances de l'application sur la même base et le même courtier, comme en production. */
@Import({TestcontainersConfiguration.class, MinioTestcontainersConfiguration.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "joutio.presence.grace=2s")
class TwoServersTests {

    @LocalServerPort int first;
    @MockitoBean JwtDecoder tokens;
    @Autowired JdbcConnectionDetails database;
    @Autowired Environment environment;
    @Autowired JdbcClient jdbc;
    @Autowired AccountService accounts;
    @Autowired BlockService blocks;
    @Autowired GameService games;
    @Autowired GameResultService results;
    @Autowired VisitService visits;

    ConfigurableApplicationContext other;
    int second;

    final PlayerIdentifier ada = new PlayerIdentifier(UUID.randomUUID());
    final PlayerIdentifier bob = new PlayerIdentifier(UUID.randomUUID());

    @BeforeEach
    void aSecondServer() {
        accounts.register(new AccountIdentifier(ada.id()), new Email(ada.id() + "@joutio.test"), null);
        accounts.register(new AccountIdentifier(bob.id()), new Email(bob.id() + "@joutio.test"), null);
        given(tokens.decode(anyString())).willAnswer(call -> Jwt.withTokenValue("t").header("alg", "none")
                .subject(call.getArgument(0)).claim("roles", List.of("ROLE_USER")).build());
        other = new SpringApplicationBuilder(JoutioApplication.class)
                .initializers(context -> ((GenericApplicationContext) context)
                        .registerBean("sharedTokens", JwtDecoder.class, () -> tokens, definition -> definition.setPrimary(true)))
                .run("--server.port=0", "--joutio.presence.grace=2s",
                        "--spring.datasource.url=" + database.getJdbcUrl(),
                        "--spring.datasource.username=" + database.getUsername(),
                        "--spring.datasource.password=" + database.getPassword(),
                        "--joutio.presence.broker.host=" + environment.getProperty("joutio.presence.broker.host"),
                        "--joutio.presence.broker.port=" + environment.getProperty("joutio.presence.broker.port"));
        second = other.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
    }

    @AfterEach
    void stopTheSecondServer() {
        other.close();
    }

    StompSession connect(PlayerIdentifier player, int port) throws Exception {
        var client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new JacksonJsonMessageConverter());
        client.setTaskScheduler(new SimpleAsyncTaskScheduler());
        var headers = new StompHeaders();
        headers.add("Authorization", "Bearer " + player.id());
        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), headers,
                new StompSessionHandlerAdapter() {}).get(5, TimeUnit.SECONDS);
    }

    BlockingQueue<Map<String, Object>> listen(StompSession device, String queue) {
        BlockingQueue<Map<String, Object>> received = new LinkedBlockingQueue<>();
        StompHeaders subscription = new StompHeaders();
        subscription.setDestination("/user/queue/" + queue);
        subscription.setReceipt("listening");
        var listening = new CompletableFuture<Void>();
        device.subscribe(subscription, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Map.class;
            }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add((Map<String, Object>) payload);
            }
        }).addReceiptTask(() -> listening.complete(null));
        assertThat(listening).succeedsWithin(Duration.ofSeconds(3));
        return received;
    }

    @Test
    void aSignalReachesEveryDeviceWhateverItsServer() throws Exception {
        StompSession phone = connect(bob, first);
        StompSession laptop = connect(bob, second);
        var onPhone = listen(phone, "feed");
        var onLaptop = listen(laptop, "feed");
        blocks.block(ada, bob);
        assertThat(onPhone.poll(3, TimeUnit.SECONDS)).containsEntry("type", "BLOCKS");
        assertThat(onLaptop.poll(3, TimeUnit.SECONDS)).containsEntry("type", "BLOCKS");
        phone.disconnect();
        laptop.disconnect();
    }

    @Test
    void comingBackOnTheOtherServerKeepsTheDuelAndItsMessages() throws Exception {
        StompSession before = connect(ada, first);
        GameIdentifier game = games.create(GameFixtures.PLAYED, GameFixtures.opponents(ada, bob), GameFixtures.questions());
        before.disconnect();
        await().atMost(Duration.ofSeconds(1)).until(() -> visits.leavesAt(ada).isPresent());
        StompSession after = connect(ada, second);
        assertThat(visits.leavesAt(ada)).isEmpty();
        var seen = listen(after, "games");
        Thread.sleep(3000);
        assertThat(games.find(game).orElseThrow().getStatus()).isEqualTo(GameStatus.IN_PROGRESS);
        seen.clear();
        games.forfeit(game, ada);
        assertThat(seen.poll(3, TimeUnit.SECONDS)).isNotNull();
        after.disconnect();
    }

    @Test
    void aSuspensionClosesTheConnectionsOfBothServers() throws Exception {
        StompSession phone = connect(ada, first);
        StompSession laptop = connect(ada, second);
        accounts.suspend(new AccountIdentifier(ada.id()), SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        await().atMost(Duration.ofSeconds(8)).until(() -> !phone.isConnected() && !laptop.isConnected());
    }

    /** Une instance morte sans prévenir : plus de signe de vie, ses connexions restent en base. */
    @Test
    void thePlayersOfALostServerHaveTheGraceThenLeave() {
        UUID lost = UUID.randomUUID();
        UUID visit = UUID.randomUUID();
        jdbc.sql("insert into server (id, alive_at, version) values (?, now() - interval '11 seconds', 0)").param(lost).update();
        jdbc.sql("insert into visit (id, player, version) values (?, ?, 0)").params(visit, ada.id()).update();
        jdbc.sql("insert into connection (id, visit_id, server) values (?, ?, ?)").params(UUID.randomUUID(), visit, lost).update();
        assertThat(visits.online(ada)).isTrue();
        await().atMost(Duration.ofSeconds(6)).until(() -> visits.leavesAt(ada).isPresent());
        assertThat(visits.lastSeenAt(ada)).isEmpty();
        await().atMost(Duration.ofSeconds(6)).until(() -> visits.lastSeenAt(ada).isPresent());
    }

    @Test
    void aServerTakenForLostBringsItsPlayersBack() throws Exception {
        StompSession device = connect(ada, second);
        jdbc.sql("delete from server").update();
        await().atMost(Duration.ofSeconds(4)).until(() -> !device.isConnected());
        StompSession back = connect(ada, second);
        await().pollDelay(Duration.ofSeconds(4)).until(() -> visits.online(ada) && visits.lastSeenAt(ada).isEmpty());
        assertThat(jdbc.sql("select count(*) from server").query(Integer.class).single()).isEqualTo(2);
        back.disconnect();
    }

    /** La session d'un navigateur ouverte sur une instance vaut sur l'autre. */
    @Test
    void aBrowserSignedInOnOneServerIsKnownByTheOther() throws Exception {
        HttpClient browser = HttpClient.newHttpClient();
        HttpResponse<Void> started = browser.send(HttpRequest.newBuilder(URI.create("http://localhost:" + first
                + "/oauth2/authorize?response_type=code&client_id=grafana&scope=openid&state=s&redirect_uri=http://localhost:3000/login/generic_oauth"
                + "&code_challenge=E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM&code_challenge_method=S256"))
                .header("Accept", "text/html").build(), HttpResponse.BodyHandlers.discarding());
        assertThat(started.headers().firstValue("Location").orElseThrow()).endsWith("/sign-in");
        String cookie = started.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
        HttpResponse<Void> resumed = browser.send(HttpRequest.newBuilder(URI.create("http://localhost:" + second + "/sign-in/continue"))
                .header("Cookie", cookie).build(), HttpResponse.BodyHandlers.discarding());
        assertThat(resumed.headers().firstValue("Location").orElseThrow()).contains("/oauth2/authorize").contains("client_id=grafana");
    }

    @Test
    void aStoppedServerLeavesNothingBehind() {
        assertThat(jdbc.sql("select count(*) from server").query(Integer.class).single()).isEqualTo(2);
        other.close();
        assertThat(jdbc.sql("select count(*) from server").query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void theResultShowsAnOpponentConnectedToTheOtherServer() throws Exception {
        StompSession adasDevice = connect(ada, first);
        StompSession bobsDevice = connect(bob, second);
        GameIdentifier game = games.create(GameFixtures.PLAYED, GameFixtures.opponents(ada, bob), GameFixtures.questions());
        games.forfeit(game, bob);
        other.getBean(GameResultService.class).enter(game, bob);
        results.enter(game, ada);
        assertThat(results.present(game, bob)).isTrue();
        var onAda = listen(adasDevice, "feed");
        bobsDevice.disconnect();
        await().atMost(Duration.ofSeconds(6)).until(() -> !results.present(game, bob));
        await().atMost(Duration.ofSeconds(3)).until(() -> onAda.stream().anyMatch(it -> it.get("type").equals("GAMES")));
        adasDevice.disconnect();
    }
}
