package com.joutio.progression.valueobject;

class StandardPlayerRatingRules implements PlayerRatingRules {

    private static final int INITIAL = 200;
    private static final int K_FACTOR = 20;

    @Override
    public int initial() {
        return INITIAL;
    }

    @Override
    public int after(int rating, int opponentRating, DuelOutcome outcome) {
        double expected = 1 / (1 + Math.pow(10, (opponentRating - rating) / 400.0));
        return (int) Math.max(0, Math.round(rating + K_FACTOR * (outcome.getElo() - expected)));
    }
}
