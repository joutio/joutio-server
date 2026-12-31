package com.joutio.progression.valueobject;

/** Les exploits d'un duel qui donnent un badge. */
public interface PlayerStatisticsRules {

    PlayerStatisticsRules STANDARD = new StandardPlayerStatisticsRules();

    boolean lightning(int fastAnswers);

    boolean streakMaster(int winStreak);
}
