package com.joutio.progression.valueobject;

/** Le calcul de l'Elo : d'où part un joueur, et combien un duel le fait bouger. */
public interface PlayerRatingRules {

    PlayerRatingRules STANDARD = new StandardPlayerRatingRules();

    int initial();

    /** Jamais sous zéro. */
    int after(int rating, int opponentRating, DuelOutcome outcome);
}
