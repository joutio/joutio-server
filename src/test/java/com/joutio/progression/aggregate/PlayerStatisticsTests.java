package com.joutio.progression.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeLevel;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.progression.valueobject.DuelOutcome;
import com.joutio.progression.valueobject.TopicTally;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlayerStatisticsTests {

    static final LocalDate DAY = LocalDate.of(2026, 12, 1);
    static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    static final TopicTally NO_TOPIC = new TopicTally(0, 0);
    static final DuelTally AVERAGE = new DuelTally(60, 3, 0, 0);

    final PlayerStatistics statistics = new PlayerStatistics(new PlayerIdentifier(UUID.randomUUID()));
    final Set<BadgeLevel> held = new HashSet<>();

    static DuelFact duel(DuelOutcome outcome, DuelTally tally, LocalDate day) {
        return new DuelFact(new GameIdentifier(UUID.randomUUID()), new TopicIdentifier(UUID.randomUUID()), new PlayerIdentifier(UUID.randomUUID()), outcome, tally, day, NOW);
    }

    static BadgeLevel level(Badge badge, BadgeTier tier) {
        return new BadgeLevel(badge, tier);
    }

    Set<BadgeLevel> play(DuelOutcome outcome, DuelTally tally, LocalDate day) {
        return play(duel(outcome, tally, day), NO_TOPIC);
    }

    Set<BadgeLevel> play(DuelFact duel, TopicTally topics) {
        return hold(statistics.played(duel).badgesAfter(duel, topics, held));
    }

    Set<BadgeLevel> hold(Set<BadgeLevel> earned) {
        assertThat(earned).noneMatch(held::contains);
        held.addAll(earned);
        return earned;
    }

    @Test
    void consecutiveDaysExtendTheStreakAndTheSameDayCountsOnce() {
        assertThat(statistics.opensDay(DAY)).isTrue();
        play(DuelOutcome.WIN, AVERAGE, DAY);
        assertThat(statistics.opensDay(DAY)).isFalse();
        play(DuelOutcome.WIN, AVERAGE, DAY);
        play(DuelOutcome.WIN, AVERAGE, DAY.plusDays(1));
        assertThat(statistics.getDayStreak()).isEqualTo(2);
        assertThat(statistics.getBestDayStreak()).isEqualTo(2);
    }

    @Test
    void aGapRestartsTheStreakButKeepsTheBest() {
        play(DuelOutcome.WIN, AVERAGE, DAY);
        play(DuelOutcome.WIN, AVERAGE, DAY.plusDays(1));
        play(DuelOutcome.WIN, AVERAGE, DAY.plusDays(3));
        assertThat(statistics.getDayStreak()).isEqualTo(1);
        assertThat(statistics.getBestDayStreak()).isEqualTo(2);
    }

    @Test
    void theStreakIsAliveTheDayItWasPlayedAndTheDayAfterOnly() {
        play(DuelOutcome.WIN, AVERAGE, DAY);
        assertThat(statistics.dayStreakOn(DAY)).isEqualTo(1);
        assertThat(statistics.dayStreakOn(DAY.plusDays(1))).isEqualTo(1);
        assertThat(statistics.dayStreakOn(DAY.plusDays(2))).isZero();
    }

    @Test
    void aFirstLostDuelEarnsTheVolumeAndMasteryEntryBadges() {
        assertThat(play(DuelOutcome.LOSS, AVERAGE, DAY)).containsExactlyInAnyOrder(level(Badge.DUELIST, BadgeTier.FER), level(Badge.MASTER, BadgeTier.FER));
    }

    @Test
    void featsComeFromTheDuelItself() {
        assertThat(play(DuelOutcome.LOSS, new DuelTally(159, 7, 4, 0), DAY)).doesNotContain(level(Badge.FIRST_WIN, BadgeTier.BRONZE), level(Badge.PERFECT, BadgeTier.OR), level(Badge.LIGHTNING, BadgeTier.ARGENT));
        assertThat(play(DuelOutcome.LOSS, new DuelTally(160, 7, 5, 0), DAY)).contains(level(Badge.PERFECT, BadgeTier.OR), level(Badge.LIGHTNING, BadgeTier.ARGENT)).doesNotContain(level(Badge.FIRST_WIN, BadgeTier.BRONZE));
        for (int i = 1; i < 10; i++) {
            assertThat(play(DuelOutcome.WIN, AVERAGE, DAY)).doesNotContain(level(Badge.STREAK_MASTER, BadgeTier.PLATINE));
        }
        assertThat(play(DuelOutcome.WIN, AVERAGE, DAY)).contains(level(Badge.STREAK_MASTER, BadgeTier.PLATINE));
    }

    @Test
    void aLadderIsReachedFromItsCounter() {
        for (int i = 0; i < 4; i++) {
            assertThat(play(DuelOutcome.DRAW, AVERAGE, DAY)).doesNotContain(level(Badge.DUELIST, BadgeTier.BRONZE));
        }
        assertThat(play(DuelOutcome.DRAW, AVERAGE, DAY)).containsExactly(level(Badge.DUELIST, BadgeTier.BRONZE));
        for (int i = 0; i < 2; i++) {
            hold(statistics.followedBy(new PlayerIdentifier(UUID.randomUUID())).badges(NO_TOPIC, held));
        }
        assertThat(held).doesNotContain(level(Badge.SOCIAL, BadgeTier.FER));
        hold(statistics.followedBy(new PlayerIdentifier(UUID.randomUUID())).badges(NO_TOPIC, held));
        hold(statistics.challenged(new GameIdentifier(UUID.randomUUID())).badges(NO_TOPIC, held));
        hold(statistics.challenged(new GameIdentifier(UUID.randomUUID())).badges(NO_TOPIC, held));
        assertThat(held).contains(level(Badge.SOCIAL, BadgeTier.FER), level(Badge.CHALLENGES, BadgeTier.FER));
    }

    @Test
    void collectionBadgesUnlockInCascade() {
        for (int i = 0; i < 10; i++) {
            hold(statistics.followedBy(new PlayerIdentifier(UUID.randomUUID())).badges(NO_TOPIC, held));
        }
        Set<BadgeLevel> earned = play(duel(DuelOutcome.WIN, new DuelTally(160, 7, 5_000, 3_000), DAY), new TopicTally(45_000, 103));
        // 34 paliers hors collection : l'argent (35) ne s'ouvre que parce que le fer et le bronze de la collection comptent.
        assertThat(earned).contains(level(Badge.COLLECTOR, BadgeTier.FER), level(Badge.COLLECTOR, BadgeTier.BRONZE), level(Badge.COLLECTOR, BadgeTier.ARGENT)).doesNotContain(level(Badge.COLLECTOR, BadgeTier.OR));
        assertThat(held).hasSize(37);
    }

    @Test
    void aBadgeIsEarnedOnce() {
        assertThat(play(DuelOutcome.WIN, AVERAGE, DAY)).contains(level(Badge.FIRST_WIN, BadgeTier.BRONZE), level(Badge.DUELIST, BadgeTier.FER));
        assertThat(play(DuelOutcome.WIN, AVERAGE, DAY)).doesNotContain(level(Badge.FIRST_WIN, BadgeTier.BRONZE), level(Badge.DUELIST, BadgeTier.FER), level(Badge.MASTER, BadgeTier.FER));
    }

    @Test
    void theAssiduityBronzeIsEarnedOnTheSeventhDay() {
        BadgeLevel bronze = level(Badge.ASSIDUITY, BadgeTier.BRONZE);
        for (int i = 0; i < 6; i++) {
            assertThat(play(DuelOutcome.WIN, AVERAGE, DAY.plusDays(i))).doesNotContain(bronze);
        }
        assertThat(play(DuelOutcome.WIN, AVERAGE, DAY.plusDays(6))).contains(bronze);
    }
}
