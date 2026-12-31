package com.joutio.progression.valueobject;

class StandardDuelGainsRules implements DuelGainsRules {

    private static final int RATED_DUELS_A_DAY = 2;

    @Override
    public boolean rated(long alreadyRatedToday) {
        return alreadyRatedToday < RATED_DUELS_A_DAY;
    }
}
