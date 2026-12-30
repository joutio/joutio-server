package com.joutio.progression.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.PlayerProgressEvent.RewardUnlocked;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeRung;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.progression.valueobject.DuelOutcome;
import com.joutio.progression.valueobject.TopicTally;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlayerProgressTests {

    static final LocalDate DAY = LocalDate.of(2026, 12, 1);
    static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    static final TopicTally NO_TOPIC = new TopicTally(0, 0);
    static final DuelTally AVERAGE = new DuelTally(60, 3, 0, 0);

    final PlayerProgress progress = new PlayerProgress(new PlayerIdentifier(UUID.randomUUID()));

    static DuelFact duel(DuelOutcome outcome, DuelTally tally, LocalDate day) {
        return new DuelFact(new GameIdentifier(UUID.randomUUID()), new TopicIdentifier(UUID.randomUUID()), new PlayerIdentifier(UUID.randomUUID()), outcome, tally, day, NOW);
    }

    static BadgeRung rung(Badge badge, BadgeTier tier) {
        return new BadgeRung(badge, tier);
    }

    Set<BadgeRung> play(DuelOutcome outcome, DuelTally tally, LocalDate day) {
        return progress.played(duel(outcome, tally, day), true, progress.ratingChange(200, outcome), NO_TOPIC);
    }

    java.util.Collection<Object> events() {
        return java.util.List.copyOf((java.util.Collection<?>) org.springframework.test.util.ReflectionTestUtils.invokeMethod(progress, "domainEvents"));
    }

    @Test
    void equalRatingsMoveByHalfOfK() {
        assertThat(progress.getRating()).isEqualTo(200);
        assertThat(progress.ratingChange(200, DuelOutcome.WIN)).isEqualTo(10);
        assertThat(progress.ratingChange(200, DuelOutcome.DRAW)).isZero();
        assertThat(progress.ratingChange(200, DuelOutcome.LOSS)).isEqualTo(-10);
    }

    @Test
    void beatingAStrongerPlayerPaysMore() {
        assertThat(progress.ratingChange(600, DuelOutcome.WIN)).isGreaterThan(progress.ratingChange(200, DuelOutcome.WIN));
    }

    @Test
    void theRatingNeverGoesBelowZero() {
        for (int i = 0; i < 40; i++) {
            progress.played(duel(DuelOutcome.LOSS, AVERAGE, DAY), true, progress.ratingChange(0, DuelOutcome.LOSS), NO_TOPIC);
            assertThat(progress.getRating()).isNotNegative();
        }
        assertThat(progress.getRating()).isZero();
        assertThat(progress.ratingChange(0, DuelOutcome.LOSS)).isZero();
        assertThat(progress.getPeakRating()).isEqualTo(200);
    }

    @Test
    void anUnratedDuelCountsInTheRecordButNotInTheRating() {
        progress.played(duel(DuelOutcome.WIN, AVERAGE, DAY), false, 0, NO_TOPIC);
        assertThat(progress.getRating()).isEqualTo(200);
        assertThat(progress.getRatedGames()).isZero();
        assertThat(progress.getWins()).isEqualTo(1);
    }

    @Test
    void consecutiveDaysExtendTheStreakAndTheSameDayCountsOnce() {
        assertThat(progress.opensDay(DAY)).isTrue();
        play(DuelOutcome.WIN, AVERAGE, DAY);
        assertThat(progress.opensDay(DAY)).isFalse();
        play(DuelOutcome.WIN, AVERAGE, DAY);
        play(DuelOutcome.WIN, AVERAGE, DAY.plusDays(1));
        assertThat(progress.getDayStreak()).isEqualTo(2);
        assertThat(progress.getBestDayStreak()).isEqualTo(2);
    }

    @Test
    void aGapRestartsTheStreakButKeepsTheBest() {
        play(DuelOutcome.WIN, AVERAGE, DAY);
        play(DuelOutcome.WIN, AVERAGE, DAY.plusDays(1));
        play(DuelOutcome.WIN, AVERAGE, DAY.plusDays(3));
        assertThat(progress.getDayStreak()).isEqualTo(1);
        assertThat(progress.getBestDayStreak()).isEqualTo(2);
    }

    @Test
    void theStreakIsAliveTheDayItWasPlayedAndTheDayAfterOnly() {
        play(DuelOutcome.WIN, AVERAGE, DAY);
        assertThat(progress.dayStreakOn(DAY)).isEqualTo(1);
        assertThat(progress.dayStreakOn(DAY.plusDays(1))).isEqualTo(1);
        assertThat(progress.dayStreakOn(DAY.plusDays(2))).isZero();
    }

    @Test
    void aFirstLostDuelEarnsTheVolumeAndMasteryEntryBadges() {
        assertThat(play(DuelOutcome.LOSS, AVERAGE, DAY)).containsExactlyInAnyOrder(rung(Badge.DUELIST, BadgeTier.FER), rung(Badge.MASTER, BadgeTier.FER));
    }

    @Test
    void featsComeFromTheDuelItself() {
        assertThat(play(DuelOutcome.LOSS, new DuelTally(159, 7, 4, 0), DAY)).doesNotContain(rung(Badge.FIRST_WIN, BadgeTier.BRONZE), rung(Badge.PERFECT, BadgeTier.OR), rung(Badge.LIGHTNING, BadgeTier.ARGENT));
        assertThat(play(DuelOutcome.LOSS, new DuelTally(160, 7, 5, 0), DAY)).contains(rung(Badge.PERFECT, BadgeTier.OR), rung(Badge.LIGHTNING, BadgeTier.ARGENT)).doesNotContain(rung(Badge.FIRST_WIN, BadgeTier.BRONZE));
        for (int i = 1; i < 10; i++) {
            assertThat(play(DuelOutcome.WIN, AVERAGE, DAY)).doesNotContain(rung(Badge.STREAK_MASTER, BadgeTier.PLATINE));
        }
        assertThat(play(DuelOutcome.WIN, AVERAGE, DAY)).contains(rung(Badge.STREAK_MASTER, BadgeTier.PLATINE));
    }

    @Test
    void aLadderIsReachedFromItsCounter() {
        for (int i = 0; i < 4; i++) {
            assertThat(play(DuelOutcome.DRAW, AVERAGE, DAY)).doesNotContain(rung(Badge.DUELIST, BadgeTier.BRONZE));
        }
        assertThat(play(DuelOutcome.DRAW, AVERAGE, DAY)).containsExactly(rung(Badge.DUELIST, BadgeTier.BRONZE));
        for (int i = 0; i < 2; i++) {
            progress.followedBy(new PlayerIdentifier(UUID.randomUUID()), NO_TOPIC, NOW);
        }
        assertThat(progress.getBadges()).doesNotContainKey(rung(Badge.SOCIAL, BadgeTier.FER));
        progress.followedBy(new PlayerIdentifier(UUID.randomUUID()), NO_TOPIC, NOW);
        progress.challenged(new GameIdentifier(UUID.randomUUID()), NO_TOPIC, NOW);
        progress.challenged(new GameIdentifier(UUID.randomUUID()), NO_TOPIC, NOW);
        assertThat(progress.getBadges()).containsKeys(rung(Badge.SOCIAL, BadgeTier.FER), rung(Badge.CHALLENGES, BadgeTier.FER));
    }

    @Test
    void collectionBadgesUnlockInCascade() {
        for (int i = 0; i < 10; i++) {
            progress.followedBy(new PlayerIdentifier(UUID.randomUUID()), NO_TOPIC, NOW);
        }
        Set<BadgeRung> earned = progress.played(duel(DuelOutcome.WIN, new DuelTally(160, 7, 5_000, 3_000), DAY), true, 10, new TopicTally(45_000, 103));
        // 34 paliers hors collection : l'argent (35) ne s'ouvre que parce que le fer et le bronze de la collection comptent.
        assertThat(earned).contains(rung(Badge.COLLECTOR, BadgeTier.FER), rung(Badge.COLLECTOR, BadgeTier.BRONZE), rung(Badge.COLLECTOR, BadgeTier.ARGENT)).doesNotContain(rung(Badge.COLLECTOR, BadgeTier.OR));
        assertThat(progress.getBadges()).hasSize(37);
    }

    @Test
    void aBadgeIsEarnedOnce() {
        assertThat(play(DuelOutcome.WIN, AVERAGE, DAY)).contains(rung(Badge.FIRST_WIN, BadgeTier.BRONZE), rung(Badge.DUELIST, BadgeTier.FER));
        assertThat(play(DuelOutcome.WIN, AVERAGE, DAY)).doesNotContain(rung(Badge.FIRST_WIN, BadgeTier.BRONZE), rung(Badge.DUELIST, BadgeTier.FER), rung(Badge.MASTER, BadgeTier.FER));
    }

    @Test
    void theAssiduityBronzeAloneUnlocksTheMicahStyle() {
        for (int i = 0; i < 6; i++) {
            play(DuelOutcome.WIN, AVERAGE, DAY.plusDays(i));
        }
        assertThat(progress.micahUnlocked()).isFalse();
        assertThat(events()).noneMatch(it -> it instanceof RewardUnlocked);
        play(DuelOutcome.WIN, AVERAGE, DAY.plusDays(6));
        assertThat(progress.micahUnlocked()).isTrue();
        assertThat(events()).filteredOn(it -> it instanceof RewardUnlocked).hasSize(1);
    }
}
