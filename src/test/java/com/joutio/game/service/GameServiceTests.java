package com.joutio.game.service;

import static com.joutio.game.GameFixtures.ADA;
import static com.joutio.game.GameFixtures.BOB;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.GameFixtures;
import com.joutio.game.aggregate.Game;
import com.joutio.game.entity.Round;
import com.joutio.game.event.GameEvent.GameCancelled;
import com.joutio.game.valueobject.CancelReason;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.game.event.GameEvent.GameEnded;
import com.joutio.game.event.GameEvent.GameForfeited;
import com.joutio.game.event.GameEvent.QuestionAnswered;
import com.joutio.game.event.GameEvent.RoundClosed;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.GameHistoryFilter;
import com.joutio.game.valueobject.GameOutcome;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.game.valueobject.HeadToHead;
import com.joutio.game.valueobject.Opponents;
import com.joutio.game.valueobject.RoundStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.event.VisitEvent.PlayerWentOffline;
import com.joutio.presence.identifier.VisitIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.Choice;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.PublishedEvents;
import org.springframework.modulith.test.PublishedEventsExtension;
import org.springframework.transaction.support.TransactionTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ExtendWith(PublishedEventsExtension.class)
class GameServiceTests {

    @Autowired GameService games;
    @Autowired AccountService accounts;
    @Autowired JdbcClient jdbc;
    @Autowired TransactionTemplate transactions;
    @Autowired ApplicationEventPublisher events;

    GameIdentifier create() {
        return games.create(GameFixtures.PLAYED, GameFixtures.opponents(ADA, BOB), GameFixtures.questions());
    }

    <T> T read(GameIdentifier id, Function<Game, T> value) {
        return transactions.execute(status -> value.apply(games.find(id).orElseThrow()));
    }

    /** La manche 1 a son heure sans que personne se soit dit prêt : aucun minuteur ne l'attend. */
    void scheduleFirstRound(GameIdentifier id) {
        jdbc.sql("update round set intro_at = now() where game_id = ? and number = 1").param(id.id()).update();
    }

    void openFirstRound(GameIdentifier id) {
        jdbc.sql("update round set status = 'ANSWERABLE', shown_at = now(), reveal_at = now(), revealed_at = now(), answer_deadline_at = now() + interval '10 seconds' where game_id = ? and number = 1").param(id.id()).update();
        jdbc.sql("update game set next_step_at = now() + interval '11 seconds' where id = ?").param(id.id()).update();
    }

    /** Une réaction relancée longtemps après le départ, par exemple après un redémarrage, ne fait perdre personne. */
    @Test
    void aReplayedDepartureForfeitsNothing() throws InterruptedException {
        GameIdentifier id = create();
        Instant anHourAgo = Instant.now().minus(Duration.ofHours(1));
        transactions.executeWithoutResult(status -> events.publishEvent(new PlayerWentOffline(new VisitIdentifier(UUID.randomUUID()), ADA, anHourAgo)));
        Thread.sleep(1000);
        assertThat(games.find(id).orElseThrow().getStatus()).isEqualTo(GameStatus.IN_PROGRESS);
    }

    @Test
    void theClockShowsAndRevealsTheFirstQuestionOnTime() {
        GameIdentifier id = create();
        games.ready(id, ADA);
        games.ready(id, BOB);
        await().atMost(Duration.ofSeconds(10)).until(() -> read(id, it -> it.getRounds().getFirst().getStatus() == RoundStatus.ANSWERABLE));
        read(id, game -> {
            Round round = game.getRounds().getFirst();
            assertThat(Duration.between(round.getIntroAt().plusMillis(2400), round.getShownAt())).isLessThan(Duration.ofMillis(150));
            assertThat(Duration.between(round.getRevealAt(), round.getRevealedAt())).isLessThan(Duration.ofMillis(150));
            return null;
        });
    }

    @Test
    void theClockCancelsAGameWhoseSecondPlayerNeverGetsReady() {
        GameIdentifier id = create();
        games.ready(id, ADA);
        await().atMost(Duration.ofSeconds(8)).until(() -> read(id, it -> it.getStatus() == GameStatus.CANCELED));
        assertThat(read(id, Game::getCancelReason)).isEqualTo(CancelReason.PLAYERS_NOT_READY);
    }

    @Test
    void twoSimultaneousAnswersBothCountAndCloseTheRoundOnce() throws Exception {
        for (int i = 0; i < 30; i++) {
            GameIdentifier id = create();
            openFirstRound(id);
            var start = new CountDownLatch(1);
            var one = CompletableFuture.runAsync(() -> { waitFor(start); games.answer(id, ADA, 1, Choice.A, 500L); });
            var two = CompletableFuture.runAsync(() -> { waitFor(start); games.answer(id, BOB, 1, Choice.B, 500L); });
            start.countDown();
            CompletableFuture.allOf(one, two).get(5, TimeUnit.SECONDS);
            Integer current = read(id, Game::getCurrentRound);
            Integer answers = read(id, it -> it.getRounds().getFirst().getAnswers().size());
            assertThat(current).isEqualTo(2);
            assertThat(answers).isEqualTo(2);
        }
    }

    @Test
    void theLastAnswerIsAnnouncedAndSoIsTheEndOfTheRound(PublishedEvents events) {
        GameIdentifier id = create();
        openFirstRound(id);
        games.answer(id, ADA, 1, Choice.A, 500L);
        assertThat(events.ofType(RoundClosed.class).matching(it -> it.game().equals(id))).isEmpty();
        games.answer(id, BOB, 1, Choice.B, 500L);
        assertThat(events.ofType(QuestionAnswered.class).matching(it -> it.game().equals(id))).extracting(QuestionAnswered::player).containsExactly(ADA, BOB);
        assertThat(events.ofType(RoundClosed.class).matching(it -> it.game().equals(id))).hasSize(1);
    }

    @Test
    void aForfeitIsAnnouncedAndSoIsTheEndOfTheGame(PublishedEvents events) {
        GameIdentifier id = create();
        games.forfeit(id, BOB);
        assertThat(events.ofType(GameForfeited.class).matching(it -> it.game().equals(id))).extracting(GameForfeited::forfeiter).containsExactly(BOB);
        assertThat(events.ofType(GameEnded.class).matching(it -> it.game().equals(id))).hasSize(1);
    }

    @Test
    void aMissedStepIsDoneByTheNextSecond() {
        GameIdentifier id = create();
        scheduleFirstRound(id);
        jdbc.sql("update game set next_step_at = now() - interval '3 seconds' where id = ?").param(id.id()).update();
        await().atMost(Duration.ofSeconds(4)).until(() -> read(id, it -> it.getRounds().getFirst().getStatus() == RoundStatus.ANNOUNCED));
    }

    @Test
    void aBrokenGameDoesNotHoldTheOthers() {
        GameIdentifier broken = create();
        GameIdentifier healthy = create();
        scheduleFirstRound(healthy);
        jdbc.sql("update game set current_round = 99 where id = ?").param(broken.id()).update();
        List.of(broken, healthy).forEach(id -> jdbc.sql("update game set next_step_at = now() - interval '3 seconds' where id = ?").param(id.id()).update());
        await().atMost(Duration.ofSeconds(4)).until(() -> read(healthy, it -> it.getRounds().getFirst().getStatus() == RoundStatus.ANNOUNCED));
        jdbc.sql("update game set next_step_at = null where id = ?").param(broken.id()).update();
    }

    private static void waitFor(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void theHistoryIsFilteredAndSorted() {
        var cleo = new PlayerIdentifier(UUID.randomUUID());
        var topic = new TopicIdentifier(UUID.randomUUID());
        var won = games.create(GameFixtures.played(topic), GameFixtures.opponents(cleo, BOB), GameFixtures.questions());
        openFirstRound(won);
        games.answer(won, cleo, 1, Choice.A, 500L);
        games.forfeit(won, BOB);
        var lost = games.create(GameFixtures.PLAYED, GameFixtures.opponents(BOB, cleo), GameFixtures.questions());
        games.forfeit(lost, cleo);
        var running = games.create(GameFixtures.played(topic), new Opponents(cleo, ADA, 1, 1, BotDifficulty.EASY), GameFixtures.questions());
        var page = PageRequest.of(0, 2, Sort.by("createdAt").descending());
        assertThat(games.history(cleo, new GameHistoryFilter(null, null, null, null), page)).extracting(Game::getId).containsExactly(running, lost);
        assertThat(games.history(cleo, new GameHistoryFilter(null, null, null, null), page).getTotalElements()).isEqualTo(3);
        assertThat(games.history(cleo, new GameHistoryFilter(topic, null, null, null), page)).extracting(Game::getId).containsExactly(running, won);
        assertThat(games.history(cleo, new GameHistoryFilter(null, BOB, null, GameOutcome.WIN), page)).extracting(Game::getId).containsExactly(won);
        assertThat(games.history(cleo, new GameHistoryFilter(null, null, true, GameOutcome.LOSS), page)).extracting(Game::getId).containsExactly(lost);
        assertThat(games.history(cleo, new GameHistoryFilter(null, null, false, GameOutcome.IN_PROGRESS), page)).extracting(Game::getId).containsExactly(running);
        assertThat(games.history(cleo, GameHistoryFilter.ALL, PageRequest.of(0, 1, JpaSort.unsafe(Sort.Direction.DESC, "firstScore")))).extracting(Game::getId).containsExactly(won);
        assertThat(games.history(cleo, GameHistoryFilter.ALL, PageRequest.of(0, 1, Sort.by("firstScore").descending()))).extracting(Game::getId).containsExactly(won);
        assertThat(games.history(cleo, GameHistoryFilter.ALL, PageRequest.of(0, 1, Sort.by("secondScore").descending())).getTotalElements()).isEqualTo(3);
        assertThat(games.between(cleo, BOB)).isEqualTo(new HeadToHead(2, 1, 1, 0));
        assertThat(games.shown(topic, List.of(cleo))).hasSize(1);
        assertThat(games.answered(cleo, topic)).isEqualTo(1);
        assertThat(games.answered(BOB, topic)).isZero();
        games.cancel(running, CancelReason.PLAYER_CANCELLED);
        assertThat(games.history(cleo, new GameHistoryFilter(null, null, null, GameOutcome.CANCELLED), page)).extracting(Game::getId).containsExactly(running);
        var drawn = games.create(GameFixtures.played(topic), GameFixtures.opponents(cleo, BOB), GameFixtures.questions());
        jdbc.sql("update game set status = 'FINISHED', next_step_at = null, ended_at = now() where id = ?").param(drawn.id()).update();
        assertThat(games.history(cleo, new GameHistoryFilter(null, null, null, GameOutcome.DRAW), page)).extracting(Game::getId).containsExactly(drawn);
        assertThat(games.between(cleo, BOB)).isEqualTo(new HeadToHead(3, 1, 1, 1));
    }

    @Test
    void aDeletedAccountCancelsItsGames(PublishedEvents events) {
        var dora = new PlayerIdentifier(UUID.randomUUID());
        var account = new AccountIdentifier(dora.id());
        accounts.register(account, new Email(dora.id() + "@joutio.test"), null);
        var against = games.create(GameFixtures.PLAYED, GameFixtures.opponents(dora, BOB), GameFixtures.questions());
        var training = games.create(GameFixtures.PLAYED, new Opponents(dora, ADA, 1, 1, BotDifficulty.EASY), GameFixtures.questions());
        accounts.delete(account);
        await().atMost(Duration.ofSeconds(4)).untilAsserted(() -> assertThat(events.ofType(GameCancelled.class).matching(it -> it.players().contains(dora))).hasSize(2));
        assertThat(List.of(against, training)).allSatisfy(id -> assertThat(read(id, Game::getCancelReason)).isEqualTo(CancelReason.ACCOUNT_DELETED));
    }
}
