package com.joutio.progression.valueobject;

class StandardDuelFactRules implements DuelFactRules {

    private static final int PERFECT_SCORE = 160;
    private static final int VICTORY_XP = 50;

    @Override
    public boolean perfect(int score) {
        return score >= PERFECT_SCORE;
    }

    @Override
    public int victoryBonus(DuelOutcome outcome) {
        return outcome == DuelOutcome.WIN ? VICTORY_XP : 0;
    }
}
