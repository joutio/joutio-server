package com.joutio.progression.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.PlayerProgress;
import com.joutio.progression.event.PlayerProgressEvent.BadgeEarned;
import com.joutio.progression.event.PossessionEvent.ArticleAcquired;
import com.joutio.progression.identifier.PlayerProgressIdentifier;
import com.joutio.progression.repository.PlayerProgresses;
import com.joutio.progression.valueobject.Article;
import com.joutio.progression.valueobject.Avatar;
import com.joutio.progression.valueobject.AvatarStyle;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeRung;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.progression.valueobject.DuelOutcome;
import com.joutio.progression.valueobject.TopicTally;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.time.LocalDate;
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
class PossessionServiceTests {

    static final BadgeRung ASSIDUITY_BRONZE = new BadgeRung(Badge.ASSIDUITY, BadgeTier.BRONZE);
    static final Avatar MICAH = new Avatar(AvatarStyle.MICAH, Map.of());

    @Autowired PossessionService possessions;
    @Autowired LockerService lockers;
    @Autowired AccountService accounts;
    @Autowired PlayerProgresses progresses;
    @Autowired ApplicationEventPublisher publisher;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient jdbc;
    @Autowired DataSource database;
    AccountIdentifier account;
    PlayerIdentifier ada;

    @BeforeEach
    void player() {
        account = new AccountIdentifier(UUID.randomUUID());
        accounts.register(account, new Email(account.id() + "@joutio.test"), null);
        ada = new PlayerIdentifier(account.id());
    }

    void earn(BadgeRung rung) {
        transactions.executeWithoutResult(status -> publisher.publishEvent(new BadgeEarned(new PlayerProgressIdentifier(UUID.randomUUID()), ada, rung)));
    }

    @Test
    void sevenDaysInARowGiveTheArticleWithTheBadge(PublishedEvents events) {
        PlayerProgress progress = new PlayerProgress(ada);
        for (int day = 1; day <= 7; day++) {
            assertThat(possessions.articles(ada)).isEmpty();
            progress.played(new DuelFact(new GameIdentifier(UUID.randomUUID()), new TopicIdentifier(UUID.randomUUID()), new PlayerIdentifier(UUID.randomUUID()),
                    DuelOutcome.LOSS, new DuelTally(0, 0, 0, 0), LocalDate.of(2026, 12, day), Instant.parse("2026-12-01T12:00:00Z")), false, 0, new TopicTally(0, 0));
        }
        progresses.save(progress);
        assertThat(possessions.articles(ada)).containsExactly(Article.MICAH_AVATAR);
        assertThat(events.ofType(ArticleAcquired.class).matching(it -> it.player().equals(ada))).hasSize(1);
    }

    @Test
    void theSameBadgeEarnedTwiceGivesOneArticle(PublishedEvents events) {
        earn(ASSIDUITY_BRONZE);
        earn(ASSIDUITY_BRONZE);
        assertThat(possessions.of(ada)).hasSize(1);
        assertThat(events.ofType(ArticleAcquired.class).matching(it -> it.player().equals(ada))).hasSize(1);
    }

    @Test
    void aBadgeWithoutRewardGivesNothing() {
        earn(new BadgeRung(Badge.ASSIDUITY, BadgeTier.FER));
        assertThat(possessions.of(ada)).isEmpty();
    }

    @Test
    void theEndOfPremiumTakesBackOnlyWhatItLent() {
        accounts.grantPremium(account, PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        lockers.wearAvatar(ada, MICAH);
        lockers.takeOffAvatar(ada);
        accounts.revokePremium(account, null, AccountIdentifier.SYSTEM);
        assertThatThrownBy(() -> lockers.wearAvatar(ada, MICAH)).isInstanceOf(Problem.class);
        earn(ASSIDUITY_BRONZE);
        lockers.wearAvatar(ada, MICAH);
        assertThat(lockers.find(ada).orElseThrow().avatar()).contains(MICAH);
    }

    @Test
    void aDeletedAccountOwnsNothing() {
        earn(ASSIDUITY_BRONZE);
        accounts.delete(account);
        await().until(() -> possessions.of(ada).isEmpty());
    }

    /** Un joueur qui avait le badge avant que les articles existent. */
    @Test
    void aBadgeEarnedBeforeTheMigrationGivesItsArticle() {
        var migrations = Flyway.configure().dataSource(database).schemas("before_articles").locations("classpath:db/migration/progression");
        migrations.target("1").load().migrate();
        UUID assiduous = existing("BRONZE");
        existing("FER");
        migrations.target("latest").load().migrate();
        assertThat(jdbc.sql("""
                select p.player || ' ' || p.article || ' ' || o.origin || ' ' || (o.acquired_at = '2026-12-01T12:00:00Z')
                from before_articles.possession p join before_articles.possession_origins o on o.possession_id = p.id""").query(String.class).list())
                .containsExactly(assiduous + " MICAH_AVATAR BADGE true");
    }

    UUID existing(String tier) {
        UUID player = UUID.randomUUID();
        UUID progress = UUID.randomUUID();
        jdbc.sql("insert into before_articles.player_progress (id, player, rating, peak_rating, rated_games, wins, draws, losses, win_streak, best_win_streak, best_score, perfect_duels, fast_answers, illustrated_answers, day_streak, best_day_streak, version) values (?, ?, 200, 200, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 7, 7, 0)")
                .params(progress, player).update();
        jdbc.sql("insert into before_articles.player_progress_badges (player_progress_id, badge, tier, earned_at) values (?, 'ASSIDUITY', ?, '2026-12-01T12:00:00Z')")
                .params(progress, tier).update();
        return player;
    }
}
