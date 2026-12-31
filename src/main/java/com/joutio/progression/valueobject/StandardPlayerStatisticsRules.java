package com.joutio.progression.valueobject;

class StandardPlayerStatisticsRules implements PlayerStatisticsRules {

    private static final int LIGHTNING_ANSWERS = 5;
    private static final int MASTER_STREAK = 10;

    @Override
    public boolean lightning(int fastAnswers) {
        return fastAnswers >= LIGHTNING_ANSWERS;
    }

    @Override
    public boolean streakMaster(int winStreak) {
        return winStreak >= MASTER_STREAK;
    }
}
