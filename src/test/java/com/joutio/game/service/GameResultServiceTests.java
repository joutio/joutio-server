package com.joutio.game.service;

import static com.joutio.game.GameFixtures.ADA;
import static com.joutio.game.GameFixtures.BOB;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.GameFixtures;
import com.joutio.game.event.GameResultEvent.ResultEntered;
import com.joutio.game.event.GameResultEvent.ResultLeft;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.Opponents;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.PublishedEvents;
import org.springframework.modulith.test.PublishedEventsExtension;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ExtendWith(PublishedEventsExtension.class)
class GameResultServiceTests {

    @Autowired GameService games;
    @Autowired GameResultService results;
    @Autowired JdbcClient jdbc;

    GameIdentifier finished() {
        GameIdentifier id = games.create(GameFixtures.PLAYED, GameFixtures.opponents(ADA, BOB), GameFixtures.questions());
        games.forfeit(id, BOB);
        return id;
    }

    @Test
    void enteringAndLeavingAreAnnouncedOnce(PublishedEvents events) {
        GameIdentifier id = finished();
        results.enter(id, ADA);
        results.enter(id, ADA);
        results.leave(id, ADA);
        results.leave(id, ADA);
        assertThat(events.ofType(ResultEntered.class).matching(it -> it.game().equals(id))).extracting(ResultEntered::player, ResultEntered::opponent)
                .containsExactly(tuple(ADA, BOB));
        assertThat(events.ofType(ResultLeft.class).matching(it -> it.game().equals(id))).extracting(ResultLeft::player, ResultLeft::opponent)
                .containsExactly(tuple(ADA, BOB));
    }

    @Test
    void enteringMakesAnOfflineOpponentLeave() {
        GameIdentifier id = finished();
        results.enter(id, ADA);
        results.enter(id, BOB);
        assertThat(results.present(id, BOB)).isTrue();
        assertThat(results.present(id, ADA)).isFalse();
    }

    @Test
    void aRunningGameAndATrainingHaveNoPresence() {
        GameIdentifier running = games.create(GameFixtures.PLAYED, GameFixtures.opponents(ADA, BOB), GameFixtures.questions());
        GameIdentifier training = games.create(GameFixtures.PLAYED, new Opponents(ADA, BOB, 1, 1, BotDifficulty.EASY), GameFixtures.questions());
        games.forfeit(training, ADA);
        results.enter(running, ADA);
        results.enter(training, ADA);
        assertThat(results.present(running, ADA)).isFalse();
        assertThat(results.present(training, ADA)).isFalse();
    }

    @Test
    void twoPlayersEnteringTogetherShareTheSameResult() throws Exception {
        for (int i = 0; i < 20; i++) {
            GameIdentifier id = finished();
            CompletableFuture.allOf(CompletableFuture.runAsync(() -> results.enter(id, ADA)), CompletableFuture.runAsync(() -> results.enter(id, BOB)))
                    .get(5, TimeUnit.SECONDS);
            assertThat(jdbc.sql("select count(*) from game_result where game = ?").param(id.id()).query(Integer.class).single()).isEqualTo(1);
        }
    }
}
