package com.joutio.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

import com.joutio.TestcontainersConfiguration;
import com.joutio.chat.aggregate.Chat;
import com.joutio.chat.valueobject.ChatStatus;
import com.joutio.chat.valueobject.MessageContent;
import com.joutio.chat.valueobject.MessageContent.EmoteMessage;
import com.joutio.chat.valueobject.MessageContent.QuickReplyMessage;
import com.joutio.chat.valueobject.QuickReply;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameResultService;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.ChallengeService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.notification.aggregate.Notification;
import com.joutio.notification.service.NotificationPreferencesService;
import com.joutio.notification.service.NotificationService;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.notification.valueobject.NotificationType;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.player.service.PlayerService;
import com.joutio.presence.service.VisitService;
import com.joutio.shared.problem.Problem;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ChatServiceTests {

    static final MessageContent HELLO = new QuickReplyMessage(QuickReply.HELLO);
    static final MessageContent CLAP = new EmoteMessage(Cosmetic.CLAP_EMOTE);

    @Autowired ChatService chats;
    @Autowired ChallengeService challenges;
    @Autowired RoomService rooms;
    @Autowired GameService games;
    @Autowired GameResultService results;
    @Autowired NotificationService notifications;
    @Autowired NotificationPreferencesService preferences;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired BlockService blocks;
    @Autowired JdbcClient jdbc;
    @Autowired TransactionTemplate transactions;
    @MockitoSpyBean VisitService presence;

    PlayerIdentifier ada;
    PlayerIdentifier bob;
    TopicIdentifier topic;
    RoomIdentifier room;

    @BeforeEach
    void aRoomWhereBobIsExpected() {
        doReturn(true).when(presence).online(any());
        ada = player();
        bob = player();
        topic = topic();
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        challenges.accept(challenge, bob);
        room = rooms.waiting(ada).getFirst().getId();
        rooms.enter(room, ada);
        reactions();
    }

    @Test
    void theChatOfTheRoomContinuesAtTheResult() {
        chats.send(room, ada, HELLO);
        GameIdentifier game = play();
        reactions();
        assertThat(contents(game)).containsExactly(HELLO);
        chats.send(game, bob, CLAP);
        assertThat(contents(game)).containsExactly(HELLO, CLAP);
    }

    @Test
    void aChatMayStartAtTheResult() {
        GameIdentifier game = play();
        chats.send(game, bob, CLAP);
        assertThat(contents(game)).containsExactly(CLAP);
    }

    @Test
    void nobodyTalksDuringTheGame() {
        GameIdentifier game = start();
        refused(() -> chats.send(room, ada, HELLO), "chat:unavailable");
        refused(() -> chats.send(game, ada, HELLO), "chat:unavailable");
    }

    @Test
    void theRobotAndAnEmptyRoomHaveNoChat() {
        RoomIdentifier training = rooms.train(ada, topic, BotDifficulty.EASY);
        RoomIdentifier shared = rooms.share(ada, topic);
        refused(() -> chats.send(training, ada, HELLO), "chat:unavailable");
        refused(() -> chats.send(shared, ada, HELLO), "chat:unavailable");
    }

    @Test
    void aNewGuestDoesNotReadTheChatOfThePreviousOne() {
        RoomIdentifier shared = rooms.share(ada, topic);
        PlayerIdentifier carl = player();
        rooms.enter(shared, bob);
        chats.send(shared, ada, HELLO);
        rooms.leave(shared, bob);
        rooms.enter(shared, carl);
        assertThat(unread(shared, carl)).isZero();
        chats.send(shared, ada, CLAP);
        assertThat(unread(shared, carl)).isEqualTo(1);
        refused(() -> chats.send(shared, bob, HELLO), "room:notFound");
    }

    @Test
    void theChatDisappearsWithARoomThatLedToNoGame() {
        chats.send(room, ada, HELLO);
        assertThat(only(bob).getRoom().getId()).isEqualTo(room);
        rooms.cancel(room, ada);
        reactions();
        assertThat(jdbc.sql("select count(*) from chat where room = ?").param(room.id()).query(Integer.class).single()).isZero();
        assertThat(only(bob).getRoom()).isNull();
    }

    @Test
    void aPresentPlayerIsNotNotified() {
        GameIdentifier game = play();
        results.enter(game, bob);
        chats.send(game, ada, HELLO);
        reactions();
        assertThat(messages(bob)).isEmpty();
    }

    @Test
    void anAbsentPlayerHasOneLineThatSaysTheLastMessageAndRingsOnce() {
        GameIdentifier game = play();
        chats.send(game, ada, HELLO);
        reactions();
        Notification first = only(bob);
        assertThat(first.getQuickReply()).isEqualTo(QuickReply.HELLO);
        assertThat(first.getGame().getId()).isEqualTo(game);
        assertThat(first.getRoom()).isNull();
        assertThat(first.pushed()).isTrue();

        chats.send(game, ada, CLAP);
        reactions();
        Notification second = only(bob);
        assertThat(second.getEmote()).isEqualTo(Cosmetic.CLAP_EMOTE);
        assertThat(second.getQuickReply()).isNull();
        assertThat(second.pushed()).isFalse();
    }

    @Test
    void readingOnAnyDeviceRemovesTheLineAndLetsTheNextOneRing() {
        GameIdentifier game = play();
        chats.send(game, ada, HELLO);
        reactions();
        chats.read(game, bob);
        reactions();
        assertThat(messages(bob)).isEmpty();
        assertThat(jdbc.sql("select second_read + first_read from chat where game = ?").param(game.id()).query(Integer.class).single()).isEqualTo(1);
        chats.send(game, ada, CLAP);
        reactions();
        assertThat(only(bob).pushed()).isTrue();
    }

    @Test
    void openingTheResultOrTheRoomRemovesTheLine() {
        chats.send(room, ada, HELLO);
        reactions();
        assertThat(messages(bob)).hasSize(1);
        rooms.enter(room, bob);
        reactions();
        assertThat(messages(bob)).isEmpty();
        GameIdentifier game = finish(started());
        chats.send(game, ada, CLAP);
        reactions();
        assertThat(messages(bob)).hasSize(1);
        results.enter(game, bob);
        reactions();
        assertThat(messages(bob)).isEmpty();
    }

    @Test
    void aDisabledCategoryWritesNothingButKeepsTheMessage() {
        preferences.disable(bob, NotificationCategory.MESSAGE);
        GameIdentifier game = play();
        chats.send(game, ada, HELLO);
        reactions();
        assertThat(messages(bob)).isEmpty();
        assertThat(contents(game)).containsExactly(HELLO);
    }

    @Test
    void anEmoteThePlayerHasNotEarnedIsRefused() {
        refused(() -> chats.send(room, ada, new EmoteMessage(Cosmetic.CROWN_EMOTE)), "chat:emoteNotUsable");
        jdbc.sql("insert into owned_cosmetic (id, player, cosmetic, acquired_at, version) values (?, ?, 'CROWN_EMOTE', now(), 0)").params(UUID.randomUUID(), ada.id()).update();
        chats.send(room, ada, new EmoteMessage(Cosmetic.CROWN_EMOTE));
    }

    @Test
    void aBlockedOrSuspendedOpponentEndsTheChat() {
        GameIdentifier game = play();
        chats.send(game, ada, HELLO);
        blocks.block(bob, ada);
        refused(() -> chats.send(game, ada, HELLO), "player:unavailable");
        assertThat(status(game)).isEqualTo(ChatStatus.ENDED);
        blocks.unblock(bob, ada);
        assertThat(status(game)).isEqualTo(ChatStatus.OPEN);
        accounts.suspend(new AccountIdentifier(bob.id()), SuspensionReason.values()[0], null, null, new AccountIdentifier(ada.id()));
        assertThat(status(game)).isEqualTo(ChatStatus.ENDED);
    }

    @Test
    void aDeletedAccountLeavesNoMessage() {
        GameIdentifier game = play();
        chats.send(game, ada, HELLO);
        chats.send(game, bob, CLAP);
        accounts.delete(new AccountIdentifier(bob.id()));
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(contents(game)).containsExactly(HELLO));
        assertThat(status(game)).isEqualTo(ChatStatus.ENDED);
    }

    @Test
    void twoFirstMessagesAtOnceShareTheSameChat() {
        GameIdentifier game = play();
        Stream.of(ada, bob).map(it -> CompletableFuture.runAsync(() -> chats.send(game, it, CLAP))).toList().forEach(CompletableFuture::join);
        assertThat(contents(game)).containsExactly(CLAP, CLAP);
    }

    GameIdentifier play() {
        return finish(start());
    }

    GameIdentifier start() {
        rooms.enter(room, bob);
        return started();
    }

    /** The clock starts it by itself, four seconds after both players are there. */
    GameIdentifier started() {
        await().atMost(Duration.ofSeconds(10)).until(() -> !games.inProgress(ada).isEmpty());
        reactions();
        return games.inProgress(ada).getFirst().getId();
    }

    GameIdentifier finish(GameIdentifier game) {
        games.forfeit(game, bob);
        reactions();
        return game;
    }

    List<MessageContent> contents(GameIdentifier game) {
        return transactions.execute(status -> chat(game).getMessages().stream().map(it -> it.content()).toList());
    }

    ChatStatus status(GameIdentifier game) {
        return transactions.execute(status -> chats.status(chat(game), ada));
    }

    int unread(RoomIdentifier id, PlayerIdentifier player) {
        return transactions.execute(status -> chats.of(rooms.find(id).orElseThrow()).orElseThrow().unread(player));
    }

    Chat chat(GameIdentifier game) {
        return chats.of(games.find(game).orElseThrow()).orElseThrow();
    }

    List<Notification> messages(PlayerIdentifier player) {
        return notifications.page(player, PageRequest.of(0, 50)).stream().filter(it -> it.getType() == NotificationType.CHAT_MESSAGE).toList();
    }

    Notification only(PlayerIdentifier player) {
        reactions();
        assertThat(messages(player)).hasSize(1);
        return messages(player).getFirst();
    }

    void reactions() {
        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Integer.class).single() == 0);
    }

    PlayerIdentifier player() {
        AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
        accounts.register(id, new Email(id.id() + "@test.fr"), null);
        PlayerIdentifier player = new PlayerIdentifier(id.id());
        await().until(() -> players.find(player).isPresent());
        return player;
    }

    TopicIdentifier topic() {
        TopicIdentifier id = new TopicIdentifier(UUID.randomUUID());
        jdbc.sql("insert into topic (id, creator, category, search_text, official, closed, updated_by, status, plays, created_at, updated_at, version) values (?, ?, 'HISTORY', '', false, false, gen_random_uuid(), 'PUBLISHED', 0, now(), now(), 0)").params(id.id(), id.id()).update();
        jdbc.sql("insert into topic_names (topic_id, language, name) values (?, 'FR', 'Histoire')").param(id.id()).update();
        IntStream.range(0, 7).forEach(it -> {
            UUID question = UUID.randomUUID();
            jdbc.sql("insert into question (id, topic, creator, correct, status, answers, correct_answers, open_reports, search_text, translated, created_at, updated_at, updated_by, version) values (?, ?, ?, 'A', 'APPROVED', 0, 0, 0, 'q', false, now(), now(), ?, 0)").params(question, id.id(), id.id(), id.id()).update();
            jdbc.sql("insert into question_wordings (question_id, language, text, a, b, c, d) values (?, 'FR', 'Q', 'a', 'b', 'c', 'd')").param(question).update();
        });
        return id;
    }

    static void refused(ThrowingCallable action, String type) {
        assertThatThrownBy(action).isInstanceOfSatisfying(Problem.class, it -> assertThat(it.getBody().getType()).hasToString("urn:joutio:" + type));
    }
}
