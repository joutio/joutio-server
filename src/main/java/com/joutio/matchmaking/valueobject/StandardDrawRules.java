package com.joutio.matchmaking.valueobject;

import com.joutio.topic.valueobject.Difficulty;

class StandardDrawRules implements DrawRules {

    private static final int MEDIUM_XP = 300;
    private static final int HARD_XP = 1_000;
    private static final int EXPERT_XP = 2_500;

    @Override
    public Difficulty difficulty(long xp) {
        if (xp >= EXPERT_XP) {
            return Difficulty.EXPERT;
        }
        if (xp >= HARD_XP) {
            return Difficulty.HARD;
        }
        return xp >= MEDIUM_XP ? Difficulty.MEDIUM : Difficulty.EASY;
    }

    @Override
    public Difficulty unknown() {
        return Difficulty.MEDIUM;
    }
}
