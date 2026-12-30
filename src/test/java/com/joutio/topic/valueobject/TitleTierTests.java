package com.joutio.topic.valueobject;

import static com.joutio.topic.valueobject.TitleTier.ARGENT;
import static com.joutio.topic.valueobject.TitleTier.BRONZE;
import static com.joutio.topic.valueobject.TitleTier.DIAMANT;
import static com.joutio.topic.valueobject.TitleTier.EMERAUDE;
import static com.joutio.topic.valueobject.TitleTier.FER;
import static com.joutio.topic.valueobject.TitleTier.OR;
import static com.joutio.topic.valueobject.TitleTier.PLATINE;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TitleTierTests {

    @ParameterizedTest
    @CsvSource({"0, FER", "499, FER", "500, BRONZE", "1499, BRONZE", "1500, ARGENT", "4000, OR", "9000, PLATINE", "21000, EMERAUDE",
            "45000, DIAMANT", "1000000, DIAMANT"})
    void theTierFollowsTheThresholds(int xp, TitleTier tier) {
        assertThat(TitleTier.of(xp)).isEqualTo(tier);
    }

    @Test
    void theTiersAreChainedAndEndAtDiamond() {
        assertThat(TitleTier.values()).containsExactly(FER, BRONZE, ARGENT, OR, PLATINE, EMERAUDE, DIAMANT);
        assertThat(FER.next()).isEqualTo(BRONZE);
        assertThat(DIAMANT.next()).isNull();
    }

    @Test
    void progressAndRemainingBracketTheCurrentTier() {
        assertThat(OR.progressPercent(4_000)).isZero();
        assertThat(OR.progressPercent(6_500)).isEqualTo(50);
        assertThat(OR.progressPercent(9_000)).isEqualTo(100);
        assertThat(OR.remainingXp(4_000)).isEqualTo(5_000);
        assertThat(OR.remainingXp(9_000)).isZero();
    }

    @Test
    void theLastTierIsAlwaysComplete() {
        assertThat(DIAMANT.progressPercent(45_000)).isEqualTo(100);
        assertThat(DIAMANT.remainingXp(45_000)).isZero();
    }
}
