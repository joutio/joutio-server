package com.joutio.progression.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Le calcul de l'Elo : d'où part un joueur, et combien un duel le fait bouger. */
public record PlayerRatingRules(int initial, int kFactor) implements ValueObject {

    public static final PlayerRatingRules STANDARD = new PlayerRatingRules(200, 20);

    /** Jamais sous zéro. */
    public int after(int rating, int opponentRating, DuelOutcome outcome) {
        double expected = 1 / (1 + Math.pow(10, (opponentRating - rating) / 400.0));
        return (int) Math.max(0, Math.round(rating + kFactor * (outcome.getElo() - expected)));
    }
}
