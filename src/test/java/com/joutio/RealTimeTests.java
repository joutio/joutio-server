package com.joutio;

import com.joutio.collection.service.LoadoutService;
import com.joutio.collection.valueobject.Avatar;
import static com.joutio.topic.TopicFixtures.draft;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import com.joutio.collection.valueobject.AvatarStyle;
import com.joutio.game.GameFixtures;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameResultService;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.CancelReason;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.service.MobileTokenService;
import com.joutio.identity.service.RefreshTokenService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.identity.valueobject.TermsVersion;
import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.MatchmakingService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.media.Images;
import com.joutio.media.MinioTestcontainersConfiguration;
import com.joutio.media.service.MediaInventoryService;
import com.joutio.media.service.MediaService;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.service.ContentNoticeService;
import com.joutio.moderation.service.PlayerReportService;
import com.joutio.moderation.valueobject.NoticeCategory;
import com.joutio.moderation.valueobject.NoticeDecision;
import com.joutio.moderation.valueobject.NotifierQuality;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.notification.service.NotificationPreferencesService;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.player.service.FollowService;
import com.joutio.player.service.PlayerService;
import com.joutio.player.valueobject.Pseudonym;
import com.joutio.presence.service.VisitService;
import com.joutio.progression.event.EarnedBadgeEvent.BadgeEarned;
import com.joutio.progression.identifier.EarnedBadgeIdentifier;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeLevel;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.event.QuestionEvent.QuestionDifficultyUpdated;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.service.TopicFollowService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.service.TopicTeamService;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.Wording;
import java.awt.Color;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.ConnectionLostException;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.scheduling.concurrent.SimpleAsyncTaskScheduler;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

/** Le temps réel vu d'un client STOMP, comme le web et le mobile. */
@Import({TestcontainersConfiguration.class, MinioTestcontainersConfiguration.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "joutio.presence.grace=1s")
class RealTimeTests {

    @LocalServerPort int port;
    @MockitoBean JwtDecoder tokens;
    @Autowired AccountService accounts;
    @Autowired MobileTokenService mobileTokens;
    @Autowired RefreshTokenService refreshTokens;
    @Autowired PlayerService players;
    @Autowired NotificationPreferencesService notificationSettings;
    @Autowired LoadoutService loadouts;
    @Autowired FollowService follows;
    @Autowired BlockService blocks;
    @Autowired GameService games;
    @Autowired GameResultService results;
    @Autowired TopicFollowService topicFollows;
    @Autowired TopicService workshop;
    @Autowired QuestionService workshopQuestions;
    @Autowired TopicTeamService topicTeam;
    @Autowired RoomService rooms;
    @Autowired MatchmakingService matchmakings;
    @Autowired VisitService visits;
    @Autowired JdbcClient jdbc;
    @Autowired TransactionTemplate transactions;
    @Autowired ApplicationEventPublisher events;
    @Autowired PlayerReportService playerReports;
    @Autowired ContentNoticeService notices;
    @Autowired MediaInventoryService media;
    @Autowired MediaService images;
    @Autowired S3Client s3;

    final PlayerIdentifier ada = new PlayerIdentifier(UUID.randomUUID());
    final PlayerIdentifier bob = new PlayerIdentifier(UUID.randomUUID());

    @BeforeEach
    void theTokenIsThePlayer() {
        accounts.register(new AccountIdentifier(ada.id()), new Email(ada.id() + "@joutio.test"), null);
        accounts.register(new AccountIdentifier(bob.id()), new Email(bob.id() + "@joutio.test"), null);
        given(tokens.decode(anyString())).willAnswer(call -> Jwt.withTokenValue("t").header("alg", "none")
                .subject(call.getArgument(0)).claim("roles", List.of("ROLE_USER")).build());
    }

    StompSession connect(PlayerIdentifier player) throws Exception {
        var client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new JacksonJsonMessageConverter());
        client.setTaskScheduler(new SimpleAsyncTaskScheduler());
        var headers = new StompHeaders();
        headers.add("Authorization", "Bearer " + player.id());
        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), headers,
                new StompSessionHandlerAdapter() {}).get(5, TimeUnit.SECONDS);
    }

    /** Ce que reçoit cet appareil sur une de ses files, une fois l'abonnement connu du serveur. */
    BlockingQueue<Map<String, Object>> listen(StompSession device, PlayerIdentifier player, String queue) {
        return subscribe(device, "/user/queue/" + queue);
    }

    BlockingQueue<Map<String, Object>> subscribe(StompSession device, String destination) {
        BlockingQueue<Map<String, Object>> received = new LinkedBlockingQueue<>();
        StompHeaders subscription = new StompHeaders();
        subscription.setDestination(destination);
        subscription.setReceipt("listening-" + destination);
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
    void aSignalLeavesAfterTheCommitAndNeverAfterARollback() throws Exception {
        StompSession device = connect(bob);
        var feed = listen(device, bob, "feed");
        transactions.executeWithoutResult(status -> {
            blocks.block(bob, new PlayerIdentifier(UUID.randomUUID()));
            status.setRollbackOnly();
        });
        assertThat(feed.poll(700, TimeUnit.MILLISECONDS)).isNull();

        blocks.block(ada, bob);
        assertThat(feed.poll(3, TimeUnit.SECONDS)).containsEntry("type", "BLOCKS").containsEntry("ids", List.of(ada.id().toString()));
        blocks.unblock(ada, bob);
        assertThat(feed.poll(3, TimeUnit.SECONDS)).containsEntry("type", "BLOCKS");
        device.disconnect();
    }

    @Test
    void everyoneLearnsThatSomeoneSearchesAndThatNobodyDoesAnymore() throws Exception {
        await().atMost(Duration.ofSeconds(3)).until(() -> players.find(ada).isPresent());
        jdbc.sql("update matchmaking set status = 'CANCELLED' where status = 'SEARCHING'").update();
        StompSession one = connect(ada);
        StompSession other = connect(bob);
        var searches = List.of(subscribe(one, "/topic/searches"), subscribe(other, "/topic/searches"));

        MatchmakingIdentifier search = matchmakings.create(ada, null);
        matchmakings.start(search, ada);
        for (var received : searches) {
            assertThat(received.poll(3, TimeUnit.SECONDS).get("searchingUntil")).isNotNull();
        }
        matchmakings.cancel(search, ada);
        for (var received : searches) {
            assertThat(received.poll(3, TimeUnit.SECONDS)).containsEntry("searchingUntil", null);
        }
        one.disconnect();
        other.disconnect();
    }

    @Test
    void eachChangeOfTheProfileOrTheAccountSendsItsSignals() throws Exception {
        AccountIdentifier account = new AccountIdentifier(ada.id());
        await().atMost(Duration.ofSeconds(3)).until(() -> players.find(ada).isPresent() && players.find(bob).isPresent());
        StompSession device = connect(ada);
        var feed = listen(device, ada, "feed");

        accounts.updateBirthDate(account, LocalDate.of(1990, 6, 15));
        assertSignals(feed, "ACCOUNT");
        players.updatePseudonym(ada, new Pseudonym("Ada_" + ada.id().toString().substring(0, 8)));
        assertSignals(feed, "PROFILE");
        players.updateLanguage(ada, Language.EN);
        assertSignals(feed, "SETTINGS");
        follows.follow(ada, bob);
        assertThat(feed.poll(3, TimeUnit.SECONDS)).containsEntry("type", "FOLLOWS").containsEntry("ids", List.of(bob.id().toString()));
        accounts.grantPremium(account, PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        assertSignals(feed, "ACCOUNT", "PROFILE", "COLLECTION");
        accounts.suspend(account, SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        assertSignals(feed, "ACCOUNT", "PROFILE", "NOTIFICATIONS");
        device.disconnect();
    }

    /** Les signaux sans identifiant d'un même changement, dans l'ordre d'envoi ou non : le broker ne le garantit pas. */
    void assertSignals(BlockingQueue<Map<String, Object>> feed, String... types) throws InterruptedException {
        List<Object> received = new ArrayList<>();
        for (int i = 0; i < types.length; i++) {
            Map<String, Object> signal = feed.poll(3, TimeUnit.SECONDS);
            assertThat(signal).containsEntry("ids", List.of());
            received.add(signal.get("type"));
        }
        assertThat(received).containsExactlyInAnyOrder((Object[]) types);
    }

    @Test
    void aNotificationIsPushedWithItsSignal() throws Exception {
        await().atMost(Duration.ofSeconds(3)).until(() -> players.find(ada).isPresent() && players.find(bob).isPresent());
        StompSession device = connect(bob);
        var toasts = listen(device, bob, "notifications");
        var feed = listen(device, bob, "feed");

        follows.follow(ada, bob);

        Map<String, Object> toast = toasts.poll(3, TimeUnit.SECONDS);
        assertThat(toast).containsEntry("type", "FOLLOW").containsEntry("read", false);
        assertThat(toast.get("actor")).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP).containsEntry("playerId", ada.id().toString());
        List<Object> types = new ArrayList<>();
        types.add(feed.poll(3, TimeUnit.SECONDS).get("type"));
        types.add(feed.poll(3, TimeUnit.SECONDS).get("type"));
        assertThat(types).containsExactlyInAnyOrder("FOLLOWS", "NOTIFICATIONS");

        notificationSettings.disable(bob, NotificationCategory.ROOM);
        assertSignals(feed, "SETTINGS");
        device.disconnect();
    }

    @Test
    void anAvatarChangeSignalsThePlayer() throws Exception {
        StompSession device = connect(ada);
        var feed = listen(device, ada, "feed");
        loadouts.wearAvatar(ada, new Avatar(AvatarStyle.BASE, Map.of()));
        assertSignals(feed, "COLLECTION", "PROFILE");
        loadouts.takeOffAvatar(ada);
        assertSignals(feed, "COLLECTION", "PROFILE");
        device.disconnect();
    }

    @Test
    void followingATopicSignalsThePlayer() throws Exception {
        TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());
        StompSession device = connect(ada);
        var feed = listen(device, ada, "feed");
        topicFollows.follow(ada, topic);
        assertThat(feed.poll(3, TimeUnit.SECONDS)).containsEntry("type", "FOLLOWED_TOPICS").containsEntry("ids", List.of(topic.id().toString()));
        topicFollows.unfollow(ada, topic);
        assertThat(feed.poll(3, TimeUnit.SECONDS)).containsEntry("type", "FOLLOWED_TOPICS");
        device.disconnect();
    }

    @Test
    void aTopicChangeSignalsItsTeam() throws Exception {
        accounts.grantPremium(new AccountIdentifier(ada.id()), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        StompSession device = connect(bob);
        var feed = listen(device, bob, "feed");
        TopicIdentifier topic = draft(workshop, ada, "Histoire");
        topicTeam.add(topic, ada, bob, TeamRole.WRITER);
        // L'ajout écrit aussi une notification, que son retrait reprend ; le broker ne garantit pas l'ordre.
        assertThat(List.of(feed.poll(3, TimeUnit.SECONDS), feed.poll(3, TimeUnit.SECONDS)))
                .extracting(signal -> signal.get("type")).containsExactlyInAnyOrder("WORKSHOP", "NOTIFICATIONS");
        workshop.rename(topic, ada, Language.FR, new TopicName("Géographie"));
        assertThat(feed.poll(3, TimeUnit.SECONDS)).containsEntry("type", "WORKSHOP");
        topicTeam.remove(topic, ada, bob);
        assertThat(List.of(feed.poll(3, TimeUnit.SECONDS), feed.poll(3, TimeUnit.SECONDS)))
                .extracting(signal -> signal.get("type")).containsExactlyInAnyOrder("WORKSHOP", "NOTIFICATIONS");
        workshop.rename(topic, ada, Language.FR, new TopicName("Histoire"));
        assertThat(feed.poll(700, TimeUnit.MILLISECONDS)).isNull();
        device.disconnect();
    }

    @Test
    void aQuestionChangeSignalsTheTeam() throws Exception {
        TopicIdentifier topic = draft(workshop, ada, "Histoire");
        StompSession device = connect(ada);
        var feed = listen(device, ada, "feed");
        QuestionIdentifier question = workshopQuestions.create(topic, ada,
                Map.of(Language.FR, new Wording("?", "a", "b", "c", "d", null)), Choice.A, null);
        assertThat(feed.poll(3, TimeUnit.SECONDS)).containsEntry("type", "WORKSHOP").containsEntry("ids", List.of(topic.id().toString()));
        workshopQuestions.approve(question, ada);
        assertThat(feed.poll(3, TimeUnit.SECONDS)).containsEntry("type", "WORKSHOP");
        workshopQuestions.delete(question, ada);
        assertThat(feed.poll(3, TimeUnit.SECONDS)).containsEntry("type", "WORKSHOP");
        device.disconnect();
    }

    @Test
    void theStaffIsToldOfAModerationChange() throws Exception {
        accounts.grantStaff(new AccountIdentifier(bob.id()));
        AccountIdentifier account = new AccountIdentifier(ada.id());
        StompSession device = connect(bob);
        var feed = listen(device, bob, "feed");

        TopicIdentifier topic = draft(workshop, ada, "Histoire");
        assertTheStaffIsTold(feed);
        QuestionIdentifier question = question(topic);
        assertTheStaffIsTold(feed);
        workshopQuestions.approve(question, ada);
        assertTheStaffIsTold(feed);
        playerReports.report(bob, ada, Set.of(PlayerReportReason.SPAM), null, null);
        assertTheStaffIsTold(feed);
        ContentNoticeIdentifier notice = notices.receive("Ana", "ana@example.test", NotifierQuality.THIRD_PARTY, "https://joutio.com/x",
                NoticeCategory.COPYRIGHT, "Copie", null, true, false, "203.0.113.7", null);
        assertTheStaffIsTold(feed);
        notices.decide(notice, NoticeDecision.REJECTED, "Rien d'illicite", bob);
        assertTheStaffIsTold(feed);
        accounts.grantPremium(account, PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        assertTheStaffIsTold(feed);
        accounts.suspend(account, SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        assertTheStaffIsTold(feed);
        device.disconnect();
    }

    @Test
    void aPlayerIsNotToldOfModeration() throws Exception {
        StompSession device = connect(bob);
        var feed = listen(device, bob, "feed");
        question(draft(workshop, ada, "Histoire"));
        accounts.suspend(new AccountIdentifier(ada.id()), SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        assertThat(feed.poll(700, TimeUnit.MILLISECONDS)).isNull();
        device.disconnect();
    }

    @Test
    void aCorrectedDifficultyDoesNotCallTheStaff() throws Exception {
        accounts.grantStaff(new AccountIdentifier(bob.id()));
        TopicIdentifier topic = draft(workshop, ada, "Histoire");
        QuestionIdentifier question = question(topic);
        StompSession adasDevice = connect(ada);
        StompSession bobsDevice = connect(bob);
        var team = listen(adasDevice, ada, "feed");
        var staff = listen(bobsDevice, bob, "feed");
        drain(team);
        drain(staff);

        transactions.executeWithoutResult(status -> events.publishEvent(new QuestionDifficultyUpdated(question, topic)));
        assertThat(team.poll(3, TimeUnit.SECONDS)).containsEntry("type", "WORKSHOP");
        assertThat(staff.poll(700, TimeUnit.MILLISECONDS)).isNull();
        List.of(adasDevice, bobsDevice).forEach(StompSession::disconnect);
    }

    @Test
    void theStaffIsToldThatAnImageWasDeleted() throws Exception {
        accounts.grantStaff(new AccountIdentifier(bob.id()));
        MinioTestcontainersConfiguration.emptyBucket(s3);
        s3.putObject(put -> put.bucket(MinioTestcontainersConfiguration.BUCKET).key("uploads/gone.jpg"), RequestBody.fromString("abc"));
        StompSession device = connect(bob);
        var staff = listen(device, bob, "feed");
        drain(staff);

        media.deleteObject("uploads/gone.jpg", false);

        assertTheStaffIsTold(staff);
        device.disconnect();
    }

    @Test
    void theStaffIsToldThatThePurgePassed() throws Exception {
        accounts.grantStaff(new AccountIdentifier(bob.id()));
        MinioTestcontainersConfiguration.emptyBucket(s3);
        var lost = images.upload(new AccountIdentifier(ada.id()), Images.png(71, 71, Color.RED), true, null, null);
        s3.deleteObject(delete -> delete.bucket(MinioTestcontainersConfiguration.BUCKET)
                .key(lost.url().substring(MinioTestcontainersConfiguration.BASE_URL.length())));
        StompSession device = connect(bob);
        var staff = listen(device, bob, "feed");
        drain(staff);

        media.purgeOrphans();
        assertTheStaffIsTold(staff);
        device.disconnect();
    }

    QuestionIdentifier question(TopicIdentifier topic) {
        return workshopQuestions.create(topic, ada, Map.of(Language.FR, new Wording("?", "a", "b", "c", "d", null)), Choice.A, null);
    }

    /** Le staff reçoit aussi ses propres signaux ; ceux d'un changement sont tous lus avant le suivant. */
    void assertTheStaffIsTold(BlockingQueue<Map<String, Object>> feed) throws InterruptedException {
        List<Map<String, Object>> received = new ArrayList<>();
        await().atMost(Duration.ofSeconds(3)).until(() -> {
            feed.drainTo(received);
            return received.stream().anyMatch(it -> it.get("type").equals("MODERATION") && it.get("ids").equals(List.of()));
        });
        drain(feed);
    }

    /** Vide la file jusqu'au calme. */
    void drain(BlockingQueue<Map<String, Object>> feed) throws InterruptedException {
        while (feed.poll(400, TimeUnit.MILLISECONDS) != null) {
        }
    }

    @Test
    void aSignalReachesEveryDeviceOfThePlayer() throws Exception {
        StompSession phone = connect(bob);
        StompSession laptop = connect(bob);
        var onPhone = listen(phone, bob, "feed");
        var onLaptop = listen(laptop, bob, "feed");
        blocks.block(ada, bob);
        assertThat(onPhone.poll(3, TimeUnit.SECONDS)).isNotNull().containsEntry("type", "BLOCKS");
        assertThat(onLaptop.poll(3, TimeUnit.SECONDS)).isNotNull().containsEntry("type", "BLOCKS");
        phone.disconnect();
        laptop.disconnect();
    }

    @Test
    void aCountedDuelSignalsBothPlayers() throws Exception {
        StompSession adasDevice = connect(ada);
        StompSession bobsDevice = connect(bob);
        var onAda = listen(adasDevice, ada, "feed");
        var onBob = listen(bobsDevice, bob, "feed");
        GameIdentifier game = games.create(GameFixtures.PLAYED, GameFixtures.opponents(ada, bob), GameFixtures.questions());
        games.forfeit(game, bob);
        assertGameReward(onAda, game);
        assertGameReward(onBob, game);
        adasDevice.disconnect();
        bobsDevice.disconnect();
    }

    void assertGameReward(BlockingQueue<Map<String, Object>> feed, GameIdentifier game) {
        await().atMost(Duration.ofSeconds(5)).until(() -> feed.stream().anyMatch(it -> it.get("type").equals("GAME_GAINS") && it.get("ids").equals(List.of(game.id().toString()))));
    }

    @Test
    void enteringARoomSignalsTheOtherPlayer() throws Exception {
        await().atMost(Duration.ofSeconds(3)).until(() -> players.find(ada).isPresent() && players.find(bob).isPresent());
        TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());
        jdbc.sql("insert into topic (id, creator, category, search_text, official, closed, updated_by, status, plays, created_at, updated_at, version) values (?, ?, 'HISTORY', '', false, false, ?, 'PUBLISHED', 0, now(), now(), 0)").params(topic.id(), ada.id(), ada.id()).update();
        jdbc.sql("insert into topic_names (topic_id, language, name) values (?, 'FR', 'Histoire')").param(topic.id()).update();
        RoomIdentifier room = rooms.share(ada, topic);
        StompSession device = connect(ada);
        var feed = listen(device, ada, "feed");
        rooms.enter(room, bob);
        assertThat(feed.poll(3, TimeUnit.SECONDS)).containsEntry("type", "ROOMS").containsEntry("ids", List.of(room.id().toString()));
        device.disconnect();
    }

    @Test
    void aSignalLeavesNoTraceInTheRegistry() {
        blocks.block(ada, bob);
        assertThat(jdbc.sql("select count(*) from event_publication where listener_id like 'com.joutio.screen.%'").query(Long.class).single()).isZero();
    }

    @Test
    void eachChangeOfADuelIsPushedToItsTwoPlayersOnly() throws Exception {
        PlayerIdentifier eve = new PlayerIdentifier(UUID.randomUUID());
        accounts.register(new AccountIdentifier(eve.id()), new Email(eve.id() + "@joutio.test"), null);
        StompSession adasDevice = connect(ada);
        StompSession bobsDevice = connect(bob);
        StompSession evesDevice = connect(eve);
        var seenByAda = listen(adasDevice, ada, "games");
        var seenByBob = listen(bobsDevice, bob, "games");
        var seenByEve = listen(evesDevice, eve, "games");

        GameIdentifier game = games.create(GameFixtures.PLAYED, GameFixtures.opponents(ada, bob), GameFixtures.questions());
        assertThat(seenByAda.poll(3, TimeUnit.SECONDS)).containsEntry("gameId", game.id().toString()).containsEntry("status", "IN_PROGRESS");
        assertThat(seenByBob.poll(3, TimeUnit.SECONDS)).containsEntry("gameId", game.id().toString());
        games.forfeit(game, bob);
        Map<String, Object> last = seenByAda.poll(3, TimeUnit.SECONDS);
        assertThat(last).containsEntry("status", "FINISHED").containsEntry("forfeiterId", bob.id().toString());
        assertThat((Integer) last.get("version")).isPositive();
        assertThat(seenByEve.poll(300, TimeUnit.MILLISECONDS)).isNull();
        List.of(adasDevice, bobsDevice, evesDevice).forEach(StompSession::disconnect);
    }

    @Test
    @SuppressWarnings("unchecked")
    void aPlayerReadsTheDuelInTheirLanguage() throws Exception {
        await().atMost(Duration.ofSeconds(3)).until(() -> players.find(ada).isPresent() && players.find(bob).isPresent());
        players.updateLanguage(bob, Language.EN);
        StompSession adasDevice = connect(ada);
        StompSession bobsDevice = connect(bob);
        var seenByAda = listen(adasDevice, ada, "games");
        var seenByBob = listen(bobsDevice, bob, "games");
        GameIdentifier game = games.create(GameFixtures.PLAYED, GameFixtures.opponents(ada, bob), GameFixtures.illustratedQuestions());
        games.ready(game, ada);
        games.ready(game, bob);
        assertThat(firstQuestion(seenByAda)).containsEntry("text", "Question 1");
        assertThat(firstQuestion(seenByBob)).containsEntry("text", "English 1");
        games.cancel(game, CancelReason.PLAYER_CANCELLED);
        List.of(adasDevice, bobsDevice).forEach(StompSession::disconnect);
    }

    /** La question de la première manche, dès qu'un état poussé la montre. */
    @SuppressWarnings("unchecked")
    Map<String, Object> firstQuestion(BlockingQueue<Map<String, Object>> duel) throws InterruptedException {
        while (true) {
            Map<String, Object> state = duel.poll(10, TimeUnit.SECONDS);
            assertThat(state).isNotNull();
            Object question = ((List<Map<String, Object>>) state.get("rounds")).getFirst().get("question");
            if (question != null) {
                return (Map<String, Object>) question;
            }
        }
    }

    /** Un appareil n'écoute que ses propres files, et n'envoie rien. */
    @ParameterizedTest
    @ValueSource(strings = {"/queue/**", "/queue/feed", "/user/topic/feed"})
    void listeningToSomeoneElseClosesTheConnection(String destination) throws Exception {
        StompSession device = connect(ada);
        device.subscribe(destination, new StompSessionHandlerAdapter() {});
        await().atMost(Duration.ofSeconds(3)).until(() -> !device.isConnected());
        StompSession other = connect(ada);
        other.send("/user/" + bob.id() + "/queue/feed", Map.of("type", "GAMES", "ids", List.of()));
        await().atMost(Duration.ofSeconds(3)).until(() -> !other.isConnected());
    }

    @Test
    void anExpiredTokenClosesTheConnection() {
        given(tokens.decode(ada.id().toString())).willThrow(new BadJwtException("expired"));
        assertThatThrownBy(() -> connect(ada)).hasCauseInstanceOf(ConnectionLostException.class);
        assertThat(visits.online(ada)).isFalse();
    }

    void assertClosed(StompSession... devices) {
        for (StompSession device : devices) {
            await().atMost(Duration.ofSeconds(8)).until(() -> !device.isConnected());
        }
    }

    @Test
    void aSuspensionClosesEveryConnectionAndRefusesTheNextOne() throws Exception {
        StompSession phone = connect(ada);
        StompSession laptop = connect(ada);
        StompSession other = connect(bob);
        accounts.suspend(new AccountIdentifier(ada.id()), SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        assertClosed(phone, laptop);
        assertThat(other.isConnected()).isTrue();
        assertThatThrownBy(() -> connect(ada)).hasCauseInstanceOf(ConnectionLostException.class);
        other.disconnect();
    }

    @Test
    void aDeletedAccountIsDisconnectedAndLeavesNoVisit() throws Exception {
        StompSession device = connect(ada);
        accounts.delete(new AccountIdentifier(ada.id()));
        assertClosed(device);
        assertThatThrownBy(() -> connect(ada)).hasCauseInstanceOf(ConnectionLostException.class);
        Thread.sleep(1500);
        assertThat(visits.lastSeenAt(ada)).isEmpty();
    }

    @Test
    void loggingOutClosesTheConnection() throws Exception {
        AccountIdentifier account = new AccountIdentifier(ada.id());
        accounts.updateBirthDate(account, LocalDate.of(1990, 6, 15));
        accounts.acceptTerms(account, new TermsVersion("2026-11-15"));
        String refresh = mobileTokens.issue(new AccountIdentifier(ada.id())).getRefreshToken().getToken().getTokenValue();
        StompSession device = connect(ada);
        refreshTokens.revoke(refresh);
        assertClosed(device);
    }

    @Test
    void theConnectionEndsWithItsToken() throws Exception {
        given(tokens.decode(ada.id().toString())).willAnswer(call -> Jwt.withTokenValue("t").header("alg", "none")
                .subject(ada.id().toString()).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(2)).build());
        StompSession device = connect(ada);
        assertThat(device.isConnected()).isTrue();
        assertClosed(device);
    }

    @Test
    void aPlayerIsOfflineOnlyAfterTheGrace() throws Exception {
        StompSession device = connect(ada);
        await().atMost(Duration.ofSeconds(3)).until(() -> visits.online(ada));
        device.disconnect();
        Thread.sleep(500);
        assertThat(visits.lastSeenAt(ada)).isEmpty();
        await().atMost(Duration.ofSeconds(3)).until(() -> visits.lastSeenAt(ada).isPresent());
        assertThat(visits.online(ada)).isFalse();
    }

    @Test
    void aQuickReconnectionGoesUnnoticed() throws Exception {
        connect(bob).disconnect();
        StompSession back = connect(bob);
        Thread.sleep(1500);
        assertThat(visits.lastSeenAt(bob)).isEmpty();
        back.disconnect();
    }

    @Test
    void leavingADuelForfeitsItButABriefCutDoesNot() throws Exception {
        GameIdentifier game = games.create(GameFixtures.PLAYED, GameFixtures.opponents(ada, bob), GameFixtures.questions());
        connect(ada).disconnect();
        StompSession back = connect(ada);
        Thread.sleep(1500);
        assertThat(games.find(game).orElseThrow().getStatus()).isEqualTo(GameStatus.IN_PROGRESS);
        back.disconnect();
        await().atMost(Duration.ofSeconds(4)).until(() -> games.find(game).orElseThrow().getStatus() == GameStatus.FINISHED);
        assertThat(games.find(game).orElseThrow().getWinner().getId()).isEqualTo(bob);
    }

    @Test
    void theOpponentSeesTheForfeitDeadlineUntilThePlayerIsBack() throws Exception {
        StompSession bobsDevice = connect(bob);
        var seenByBob = listen(bobsDevice, bob, "games");
        StompSession adasDevice = connect(ada);
        GameIdentifier game = games.create(GameFixtures.PLAYED, GameFixtures.opponents(ada, bob), GameFixtures.questions());
        assertThat(seenByBob.poll(3, TimeUnit.SECONDS)).containsEntry("opponentForfeitAt", null);

        Instant cut = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        adasDevice.disconnect();
        Instant forfeitAt = Instant.parse((String) await().atMost(Duration.ofSeconds(3))
                .until(() -> seenByBob.poll(1, TimeUnit.SECONDS), it -> it != null && it.get("opponentForfeitAt") != null)
                .get("opponentForfeitAt"));
        assertThat(forfeitAt).isBetween(cut.plusSeconds(1), Instant.now().plusSeconds(1));

        StompSession back = connect(ada);
        await().atMost(Duration.ofSeconds(3))
                .until(() -> seenByBob.poll(1, TimeUnit.SECONDS), it -> it != null && it.get("opponentForfeitAt") == null);
        games.cancel(game, CancelReason.PLAYER_CANCELLED);
        List.of(bobsDevice, back).forEach(StompSession::disconnect);
    }

    @Test
    void aFollowedPlayerArrivingIsAnnouncedToTheConnectedFollower() throws Exception {
        await().atMost(Duration.ofSeconds(3)).until(() -> players.find(ada).isPresent() && players.find(bob).isPresent());
        follows.follow(ada, bob);
        StompSession device = connect(ada);
        var arrivals = listen(device, ada, "presence");
        StompSession bobsDevice = connect(bob);
        assertThat(arrivals.poll(3, TimeUnit.SECONDS)).containsEntry("presence", "ONLINE")
                .extractingByKey("player").asInstanceOf(InstanceOfAssertFactories.MAP).containsEntry("playerId", bob.id().toString());

        bobsDevice.disconnect();
        await().atMost(Duration.ofSeconds(4)).until(() -> visits.lastSeenAt(bob).isPresent());
        connect(bob).disconnect();
        assertThat(arrivals.poll(1, TimeUnit.SECONDS)).as("une absence courte ne s'annonce pas").isNull();
        jdbc.sql("update visit set last_seen_at = now() - interval '16 minutes', leaves_at = null where player = ?").param(bob.id()).update();
        connect(bob).disconnect();
        assertThat(arrivals.poll(3, TimeUnit.SECONDS)).isNotNull();
        device.disconnect();
    }

    /** Réseau coupé net : aucune fermeture, plus aucun battement. */
    @Test
    void aSilentDeviceIsNoticed() throws Exception {
        var silent = HttpClient.newHttpClient().newWebSocketBuilder().subprotocols("v12.stomp")
                .buildAsync(URI.create("ws://localhost:" + port + "/ws"), new WebSocket.Listener() {}).get(5, TimeUnit.SECONDS);
        silent.sendText("CONNECT\naccept-version:1.2\nheart-beat:4000,4000\nAuthorization:Bearer " + ada.id() + "\n\n\0", true);
        await().atMost(Duration.ofSeconds(3)).until(() -> visits.online(ada));
        await().atMost(Duration.ofSeconds(16)).until(() -> !visits.online(ada));
        silent.abort();
    }

    @Test
    void theOpponentIsToldWhoEntersAndLeavesTheResult() throws Exception {
        StompSession bobsDevice = connect(bob);
        GameIdentifier game = finishedDuel();
        var onBob = listen(bobsDevice, bob, "feed");
        results.enter(game, ada);
        assertThat(onBob.poll(3, TimeUnit.SECONDS)).containsEntry("type", "GAMES").containsEntry("ids", List.of(game.id().toString()));
        results.leave(game, ada);
        assertThat(onBob.poll(3, TimeUnit.SECONDS)).containsEntry("type", "GAMES").containsEntry("ids", List.of(game.id().toString()));
        bobsDevice.disconnect();
    }

    @Test
    void aCutLongerThanTheGraceLeavesTheResultButABriefOneDoesNot() throws Exception {
        connect(ada).disconnect();
        StompSession back = connect(ada);
        GameIdentifier game = finishedDuel();
        results.enter(game, ada);
        back.disconnect();
        back = connect(ada);
        Thread.sleep(1500);
        assertThat(results.present(game, ada)).isTrue();
        back.disconnect();
        await().atMost(Duration.ofSeconds(4)).until(() -> !results.present(game, ada));
    }

    /** Un duel terminé et compté : ses signaux sont déjà partis. */
    GameIdentifier finishedDuel() {
        GameIdentifier game = games.create(GameFixtures.PLAYED, GameFixtures.opponents(ada, bob), GameFixtures.questions());
        games.forfeit(game, bob);
        await().atMost(Duration.ofSeconds(5)).until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Long.class).single() == 0);
        return game;
    }

    @Test
    void anAcquiredCosmeticSignalsThePlayer() throws Exception {
        StompSession device = connect(ada);
        var feed = listen(device, ada, "feed");
        BadgeLevel level = new BadgeLevel(Badge.ASSIDUITY, BadgeTier.BRONZE);
        transactions.executeWithoutResult(status -> events.publishEvent(new BadgeEarned(new EarnedBadgeIdentifier(UUID.randomUUID()), ada, level, Instant.now())));
        List<Object> types = List.of(feed.poll(3, TimeUnit.SECONDS).get("type"), feed.poll(3, TimeUnit.SECONDS).get("type"));
        assertThat(types).containsExactlyInAnyOrder("PROGRESSION", "COLLECTION");
        device.disconnect();
    }
}
