package com.joutio.collection.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.collection.event.OwnedCosmeticEvent.CosmeticAcquired;
import com.joutio.collection.valueobject.Avatar;
import com.joutio.collection.valueobject.AvatarStyle;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.game.event.GameEvent.GameEnded;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.EarnedBadgeEvent.BadgeEarned;
import com.joutio.progression.identifier.EarnedBadgeIdentifier;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeLevel;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.shared.problem.Problem;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.List;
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
class OwnedCosmeticServiceTests {

    static final BadgeLevel ASSIDUITY_BRONZE = new BadgeLevel(Badge.ASSIDUITY, BadgeTier.BRONZE);
    static final Instant EARNED_AT = Instant.parse("2026-12-01T12:00:00Z");
    static final Avatar MICAH = new Avatar(AvatarStyle.MICAH, Map.of());

    @Autowired OwnedCosmeticService ownedCosmetics;
    @Autowired LoadoutService loadouts;
    @Autowired AccountService accounts;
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

    void earn(BadgeLevel level) {
        transactions.executeWithoutResult(status -> publisher.publishEvent(new BadgeEarned(new EarnedBadgeIdentifier(UUID.randomUUID()), ada, level, EARNED_AT)));
        awaitReactions();
    }

    void awaitReactions() {
        await().until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Integer.class).single() == 0);
    }

    @Test
    void sevenDaysInARowGiveTheCosmeticOfTheBadge(PublishedEvents events) {
        TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());
        for (int day = 1; day <= 7; day++) {
            assertThat(ownedCosmetics.cosmetics(ada)).isEmpty();
            PlayerIdentifier bob = new PlayerIdentifier(UUID.randomUUID());
            GameEnded duel = new GameEnded(new GameIdentifier(UUID.randomUUID()), topic, List.of(ada, bob), null, bob,
                    new DuelTally(0, 0, 0, 0), new DuelTally(20, 1, 0, 0), List.of(), Instant.parse("2026-12-0" + day + "T12:00:00Z"));
            transactions.executeWithoutResult(status -> publisher.publishEvent(duel));
            awaitReactions();
        }
        assertThat(ownedCosmetics.cosmetics(ada)).containsExactly(Cosmetic.MICAH_AVATAR);
        assertThat(events.ofType(CosmeticAcquired.class).matching(it -> it.player().equals(ada))).hasSize(1);
    }

    @Test
    void theSameBadgeEarnedTwiceGivesOneCosmetic(PublishedEvents events) {
        earn(ASSIDUITY_BRONZE);
        earn(ASSIDUITY_BRONZE);
        assertThat(ownedCosmetics.of(ada)).singleElement().satisfies(it -> assertThat(it.getAcquiredAt()).isEqualTo(EARNED_AT));
        assertThat(events.ofType(CosmeticAcquired.class).matching(it -> it.player().equals(ada))).hasSize(1);
    }

    @Test
    void aBadgeAlsoGivesItsEmote() {
        earn(new BadgeLevel(Badge.WINNER, BadgeTier.PLATINE));
        assertThat(ownedCosmetics.cosmetics(ada)).containsExactly(Cosmetic.CROWN_EMOTE);
    }

    @Test
    void aBadgeAlsoGivesItsTrait() {
        earn(new BadgeLevel(Badge.PRECISION, BadgeTier.BRONZE));
        assertThat(ownedCosmetics.cosmetics(ada)).containsExactly(Cosmetic.MICAH_SQUARE_GLASSES_TRAIT);
    }

    @Test
    void aBadgeWithoutRewardGivesNothing() {
        earn(new BadgeLevel(Badge.ASSIDUITY, BadgeTier.FER));
        assertThat(ownedCosmetics.of(ada)).isEmpty();
    }

    @Test
    void theEndOfPremiumTakesBackOnlyWhatItLent() {
        accounts.grantPremium(account, PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        loadouts.wearAvatar(ada, MICAH);
        loadouts.takeOffAvatar(ada);
        accounts.revokePremium(account, null, AccountIdentifier.SYSTEM);
        assertThatThrownBy(() -> loadouts.wearAvatar(ada, MICAH)).isInstanceOf(Problem.class);
        earn(ASSIDUITY_BRONZE);
        loadouts.wearAvatar(ada, MICAH);
        assertThat(loadouts.find(ada).orElseThrow().avatar()).contains(MICAH);
    }

    @Test
    void aDeletedAccountOwnsNothing() {
        earn(ASSIDUITY_BRONZE);
        accounts.delete(account);
        await().until(() -> ownedCosmetics.of(ada).isEmpty());
    }

    /** Un joueur qui avait le badge avant que les cosmétiques existent. */
    @Test
    void aBadgeEarnedBeforeTheMigrationsGivesItsCosmetic() {
        var migrations = Flyway.configure().dataSource(database).schemas("before_cosmetics").locations("classpath:db/migration/progression");
        migrations.target("1").load().migrate();
        UUID assiduous = existing("ASSIDUITY", "BRONZE");
        existing("ASSIDUITY", "FER");
        UUID duelist = existing("DUELIST", "OR");
        UUID observer = existing("VISION", "BRONZE");
        migrations.target("latest").load().migrate();
        Flyway.configure().dataSource(database).schemas("before_cosmetics").locations("classpath:db/migration/collection")
                .table("flyway_schema_history_collection").baselineOnMigrate(true).baselineVersion("0").load().migrate();
        assertThat(jdbc.sql("""
                select player || ' ' || cosmetic || ' ' || (acquired_at = '2026-12-01T12:00:00Z')
                from before_cosmetics.owned_cosmetic""").query(String.class).list())
                .containsExactlyInAnyOrder(assiduous + " MICAH_AVATAR true", duelist + " ROCKET_EMOTE true",
                        observer + " MICAH_ROUND_GLASSES_TRAIT true");
    }

    UUID existing(String badge, String tier) {
        UUID player = UUID.randomUUID();
        UUID progress = UUID.randomUUID();
        jdbc.sql("insert into before_cosmetics.player_progress (id, player, rating, peak_rating, rated_games, wins, draws, losses, win_streak, best_win_streak, best_score, perfect_duels, fast_answers, illustrated_answers, day_streak, best_day_streak, version) values (?, ?, 200, 200, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 7, 7, 0)")
                .params(progress, player).update();
        jdbc.sql("insert into before_cosmetics.player_progress_badges (player_progress_id, badge, tier, earned_at) values (?, ?, ?, '2026-12-01T12:00:00Z')")
                .params(progress, badge, tier).update();
        return player;
    }
}
