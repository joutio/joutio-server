package com.joutio.progression.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Les exploits d'un duel qui donnent un badge. */
public record PlayerStatisticsRules(int lightningAnswers, int masterStreak) implements ValueObject {

    public static final PlayerStatisticsRules STANDARD = new PlayerStatisticsRules(5, 10);

    public boolean lightning(int fastAnswers) {
        return fastAnswers >= lightningAnswers;
    }

    public boolean streakMaster(int winStreak) {
        return winStreak >= masterStreak;
    }
}
