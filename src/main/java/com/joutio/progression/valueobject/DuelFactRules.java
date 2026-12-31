package com.joutio.progression.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Ce que rapporte un duel gagné, et le score d'un duel parfait. */
public record DuelFactRules(int perfectScore, int victoryXp) implements ValueObject {

    public static final DuelFactRules STANDARD = new DuelFactRules(160, 50);

    public boolean perfect(int score) {
        return score >= perfectScore;
    }

    public int victoryBonus(DuelOutcome outcome) {
        return outcome == DuelOutcome.WIN ? victoryXp : 0;
    }
}
