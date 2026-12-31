package com.joutio.progression.valueobject;

/** Ce que rapporte un duel gagné, et le score d'un duel parfait. */
public interface DuelFactRules {

    DuelFactRules STANDARD = new StandardDuelFactRules();

    boolean perfect(int score);

    int victoryBonus(DuelOutcome outcome);
}
