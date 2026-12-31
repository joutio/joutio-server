package com.joutio.progression.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.player.event.FollowEvent.PlayerFollowed;
import com.joutio.player.identifier.FollowIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.EarnedBadgeEvent.BadgeEarned;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeLevel;
import com.joutio.progression.valueobject.BadgeStanding;
import com.joutio.progression.valueobject.BadgeTier;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.modulith.test.PublishedEvents;
import org.springframework.transaction.support.TransactionTemplate;

@ApplicationModuleTest(mode = BootstrapMode.ALL_DEPENDENCIES)
@Import(TestcontainersConfiguration.class)
class EarnedBadgeServiceTests {

    @Autowired EarnedBadgeService badges;
    @Autowired ApplicationEventPublisher publisher;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient jdbc;
    @Autowired DataSource database;
    PlayerIdentifier ada;

    @BeforeEach
    void player() {
        ada = new PlayerIdentifier(UUID.randomUUID());
    }

    BadgeStanding social() {
        return badges.standings(ada).stream().filter(it -> it.badge() == Badge.SOCIAL).findFirst().orElseThrow();
    }

    void follow(PlayerIdentifier follower) {
        transactions.executeWithoutResult(status -> publisher.publishEvent(new PlayerFollowed(new FollowIdentifier(UUID.randomUUID()), follower, ada)));
        await().until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Integer.class).single() == 0);
    }

    @Test
    void theThirdFollowerEarnsTheBadgeOnceWithItsCounter(PublishedEvents events) {
        PlayerIdentifier bob = new PlayerIdentifier(UUID.randomUUID());
        follow(bob);
        follow(new PlayerIdentifier(UUID.randomUUID()));
        follow(bob);
        assertThat(social().current()).isEqualTo(2);
        assertThat(social().earned()).isEmpty();
        follow(new PlayerIdentifier(UUID.randomUUID()));
        follow(new PlayerIdentifier(UUID.randomUUID()));
        assertThat(social().current()).isEqualTo(4);
        assertThat(social().earned()).containsOnlyKeys(BadgeTier.FER);
        assertThat(events.ofType(BadgeEarned.class).matching(it -> it.player().equals(ada) && it.level().equals(new BadgeLevel(Badge.SOCIAL, BadgeTier.FER)))).hasSize(1);
    }

    /** Un joueur dont l'Elo, les compteurs et les badges tenaient dans une seule table. */
    @Test
    void theMigrationKeepsTheRatingTheCountersAndTheBadges() {
        var migrations = Flyway.configure().dataSource(database).schemas("before_split").locations("classpath:db/migration/progression");
        migrations.target("2").load().migrate();
        UUID progress = UUID.randomUUID();
        UUID follower = UUID.randomUUID();
        jdbc.sql("insert into before_split.player_progress (id, player, rating, peak_rating, rated_games, wins, draws, losses, win_streak, best_win_streak, best_score, perfect_duels, fast_answers, illustrated_answers, day_streak, best_day_streak, version) values (?, ?, 340, 360, 12, 8, 1, 3, 2, 5, 150, 0, 9, 4, 1, 3, 12)")
                .params(progress, ada.id()).update();
        jdbc.sql("insert into before_split.player_progress_badges (player_progress_id, badge, tier, earned_at) values (?, 'DUELIST', 'BRONZE', '2026-12-01T12:00:00Z')").param(progress).update();
        jdbc.sql("insert into before_split.player_progress_followers (player_progress_id, id) values (?, ?)").params(progress, follower).update();
        migrations.target("latest").load().migrate();
        assertThat(jdbc.sql("select rating, peak_rating, rated_games from before_split.player_rating where player = ?").param(ada.id()).query().singleRow())
                .isEqualTo(Map.of("rating", 340, "peak_rating", 360, "rated_games", 12));
        assertThat(jdbc.sql("select wins, best_win_streak from before_split.player_statistics where player = ?").param(ada.id()).query().singleRow())
                .isEqualTo(Map.of("wins", 8, "best_win_streak", 5));
        assertThat(jdbc.sql("select badge || ' ' || tier || ' ' || (earned_at = '2026-12-01T12:00:00Z') from before_split.earned_badge where player = ?").param(ada.id()).query(String.class).list())
                .containsExactly("DUELIST BRONZE true");
        assertThat(jdbc.sql("select id from before_split.player_statistics_followers where player_statistics_id = ?").param(progress).query(UUID.class).list()).containsExactly(follower);
    }
}
