package com.joutio.progression.valueobject;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.joutio.topic.valueobject.TitleTier;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class BadgeTests {

    static final List<Badge> LADDERS = Arrays.stream(Badge.values()).filter(it -> it.type() == BadgeType.LADDER).toList();

    static List<Integer> targets(Badge badge) {
        return badge.tiers().stream().map(badge::target).toList();
    }

    @Test
    void theCatalogueHasTwelveLaddersAndFourFeats() {
        assertThat(Badge.values()).hasSize(16);
        assertThat(LADDERS).hasSize(12).extracting(Badge::family).doesNotHaveDuplicates().doesNotContain(BadgeFamily.EXPLOIT);
        assertThat(LADDERS).extracting(Badge::metric).doesNotHaveDuplicates();
    }

    @Test
    void everyLadderHasSevenIncreasingTiers() {
        assertThat(LADDERS).allSatisfy(badge -> {
            assertThat(badge.tiers()).containsExactly(BadgeTier.values());
            assertThat(targets(badge)).isSorted().doesNotHaveDuplicates().allMatch(it -> it > 0);
        });
    }

    @Test
    void aFeatHasASingleTier() {
        assertThat(Arrays.stream(Badge.values()).filter(it -> it.type() == BadgeType.FEAT))
                .containsExactly(Badge.FIRST_WIN, Badge.LIGHTNING, Badge.PERFECT, Badge.STREAK_MASTER)
                .allMatch(it -> it.family() == BadgeFamily.EXPLOIT && it.metric() == BadgeMetric.ONE_SHOT && it.tiers().size() == 1);
        assertThatIllegalArgumentException().isThrownBy(() -> new BadgeLevel(Badge.FIRST_WIN, BadgeTier.OR));
    }

    @Test
    void theMasteryBadgeFollowsTheTitleThresholds() {
        assertThat(targets(Badge.MASTER)).containsExactly(1, 500, 1_500, 4_000, 9_000, 21_000, 45_000);
        assertThat(targets(Badge.MASTER).stream().skip(1))
                .containsExactlyElementsOf(Arrays.stream(TitleTier.values()).skip(1).map(TitleTier::getXp).toList());
    }

    @Test
    void everyCollectionTierIsReachable() {
        int levels = Arrays.stream(Badge.values()).mapToInt(it -> it.tiers().size()).sum();
        assertThat(levels).isEqualTo(88);
        assertThat(targets(Badge.COLLECTOR)).allMatch(it -> it < levels);
    }
}
