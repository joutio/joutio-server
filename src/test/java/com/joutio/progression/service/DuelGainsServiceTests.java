package com.joutio.progression.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.event.GameEvent.GameEnded;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.player.event.FollowEvent.PlayerFollowed;
import com.joutio.player.identifier.FollowIdentifier;
import com.joutio.progression.event.RoomPlayed;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionTemplate;
import static org.awaitility.Awaitility.await;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.DuelGainsEvent.DuelRecorded;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.modulith.test.Scenario;

@ApplicationModuleTest(mode = BootstrapMode.ALL_DEPENDENCIES)
@Import(TestcontainersConfiguration.class)
class DuelGainsServiceTests {

    @Autowired DuelGainsService gains;
    @Autowired PlayerRatingService ratings;
    @Autowired PlayerStatisticsService statistics;
    @Autowired EarnedBadgeService badges;
    @Autowired JdbcClient jdbc;
    @Autowired ApplicationEventPublisher events;
    @Autowired TransactionTemplate transactions;
    PlayerIdentifier ada;
    PlayerIdentifier bob;
    TopicIdentifier topic;

    @BeforeEach
    void players() {
        ada = new PlayerIdentifier(UUID.randomUUID());
        bob = new PlayerIdentifier(UUID.randomUUID());
        topic = new TopicIdentifier(UUID.randomUUID());
    }

    GameEnded duel() {
        return new GameEnded(new GameIdentifier(UUID.randomUUID()), topic, List.of(ada, bob), null, ada,
                new DuelTally(160, 7, 5, 2), new DuelTally(40, 2, 0, 0), List.of(), Instant.parse("2026-12-24T12:00:00Z"));
    }

    void play(Scenario scenario, GameEnded event) {
        scenario.publish(event).andWaitForEventOfType(DuelRecorded.class).matching(it -> it.player().equals(bob) && it.game().equals(event.game())).toArrive();
    }

    int count(String table, PlayerIdentifier player) {
        return jdbc.sql("select count(*) from " + table + " where player = ?").param(player.id()).query(Integer.class).single();
    }

    int rows(PlayerIdentifier player) {
        return Stream.of("player_rating", "player_statistics", "earned_badge", "topic_mastery", "duel_gains").mapToInt(it -> count(it, player)).sum();
    }

    @Test
    void aFinishedDuelCountsOnceForBothPlayers(Scenario scenario) {
        GameEnded event = duel();
        play(scenario, event);
        scenario.publish(event).andWaitForStateChange(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Integer.class).single(), it -> it == 0);
        assertThat(ratings.of(ada).getRating()).isEqualTo(210);
        assertThat(ratings.of(bob).getRating()).isEqualTo(190);
        assertThat(jdbc.sql("select xp from topic_mastery where player = ?").param(ada.id()).query(Integer.class).single()).isEqualTo(210);
        assertThat(count("duel_gains", ada)).isEqualTo(1);
        assertThat(jdbc.sql("select badge || ':' || tier from duel_gains_badges b join duel_gains g on g.id = b.duel_gains_id where g.player = ? order by 1").param(ada.id()).query(String.class).list())
                .containsExactly("DUELIST:FER", "FIRST_WIN:BRONZE", "LIGHTNING:ARGENT", "MASTER:FER", "PERFECT:OR");
        assertThat(count("earned_badge", ada)).isEqualTo(5);
        assertThat(badges.standings(ada).stream().filter(it -> it.badge() == Badge.DUELIST).findFirst().orElseThrow().earned())
                .containsExactly(Map.entry(BadgeTier.FER, event.endedAt()));
    }

    @Test
    void theThirdDuelOfTheDayAgainstTheSameOpponentIsNotRated(Scenario scenario) {
        for (int i = 0; i < 3; i++) {
            play(scenario, duel());
        }
        assertThat(ratings.of(ada).getRatedGames()).isEqualTo(2);
        assertThat(statistics.of(ada).getWins()).isEqualTo(3);
    }

    GameEnded between(PlayerIdentifier first, PlayerIdentifier second, BotDifficulty bot, Instant endedAt) {
        return new GameEnded(new GameIdentifier(UUID.randomUUID()), topic, List.of(first, second), bot, first,
                new DuelTally(100, 5, 0, 0), new DuelTally(40, 2, 0, 0), List.of(), endedAt);
    }

    void publish(Object event) {
        transactions.executeWithoutResult(status -> events.publishEvent(event));
    }

    void awaitReactions() {
        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Integer.class).single() == 0);
    }

    @Test
    void theDailyLimitStartsAgainTheNextDay(Scenario scenario) {
        for (int i = 0; i < 3; i++) {
            play(scenario, duel());
        }
        play(scenario, between(ada, bob, null, Instant.parse("2026-12-24T23:30:00Z")));
        // 23 h 30 UTC, c'est déjà le 25 à Paris.
        assertThat(ratings.of(ada).getRatedGames()).isEqualTo(3);
        assertThat(statistics.of(ada).getDayStreak()).isEqualTo(2);
    }

    @Test
    void twoDuelsEndingTogetherBothCount() {
        for (int i = 0; i < 10; i++) {
            PlayerIdentifier player = new PlayerIdentifier(UUID.randomUUID());
            var both = Stream.of(1, 2)
                    .map(it -> between(player, new PlayerIdentifier(UUID.randomUUID()), null, Instant.parse("2026-12-24T12:00:00Z")))
                    .map(it -> CompletableFuture.runAsync(() -> publish(it)))
                    .toList();
            both.forEach(CompletableFuture::join);
            awaitReactions();
            assertThat(statistics.of(player).getWins()).isEqualTo(2);
            assertThat(ratings.of(player).getRatedGames()).isEqualTo(2);
            assertThat(count("duel_gains", player)).isEqualTo(2);
            assertThat(jdbc.sql("select xp from topic_mastery where player = ?").param(player.id()).query(Integer.class).single()).isEqualTo(300);
        }
    }

    @Test
    void theStreakFallsAfterAWholeDayWithoutPlaying() {
        publish(between(ada, bob, null, Instant.now().minus(Duration.ofDays(3))));
        awaitReactions();
        assertThat(statistics.dayStreak(ada)).isZero();
        publish(between(ada, bob, null, Instant.now()));
        awaitReactions();
        assertThat(statistics.dayStreak(ada)).isEqualTo(1);
    }

    @Test
    void theGainsOfADuelAreThoseOfItsTwoPlayers() {
        GameEnded event = duel();
        publish(event);
        awaitReactions();
        assertThat(gains.of(event.game())).extracting(it -> it.getPlayer().getId()).containsExactlyInAnyOrder(ada, bob);
    }

    @Test
    void aTrainingCountsNothing() {
        publish(between(ada, bob, BotDifficulty.NORMAL, Instant.parse("2026-12-24T12:00:00Z")));
        awaitReactions();
        assertThat(rows(ada)).isZero();
    }

    @Test
    void aFollowerCountsOnce() {
        PlayerFollowed followed = new PlayerFollowed(new FollowIdentifier(UUID.randomUUID()), bob, ada);
        publish(followed);
        awaitReactions();
        publish(followed);
        awaitReactions();
        assertThat(jdbc.sql("select count(*) from player_statistics_followers f join player_statistics p on p.id = f.player_statistics_id where p.player = ?")
                .param(ada.id()).query(Integer.class).single()).isEqualTo(1);
    }

    record Played(GameIdentifier game, PlayerIdentifier initiator, boolean challenge) implements RoomPlayed {}

    @Test
    void aPlayedChallengeCountsForItsIssuerOnly() {
        Played played = new Played(new GameIdentifier(UUID.randomUUID()), ada, true);
        publish(played);
        publish(new Played(new GameIdentifier(UUID.randomUUID()), bob, false));
        awaitReactions();
        publish(played);
        awaitReactions();
        String challenges = "select count(*) from player_statistics_challenges c join player_statistics p on p.id = c.player_statistics_id where p.player = ?";
        assertThat(jdbc.sql(challenges).param(ada.id()).query(Integer.class).single()).isEqualTo(1);
        assertThat(jdbc.sql(challenges).param(bob.id()).query(Integer.class).single()).isZero();
    }

    @Test
    void aDeletedAccountKeepsNoProgress(Scenario scenario) {
        play(scenario, duel());
        scenario.publish(new AccountDeleted(new AccountIdentifier(ada.id()))).andWaitForStateChange(() -> rows(ada), it -> it == 0);
    }
}