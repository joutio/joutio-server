package com.joutio.matchmaking.valueobject;

import com.joutio.topic.valueobject.Difficulty;
import org.jmolecules.ddd.types.ValueObject;

/** La difficulté visée par le tirage des questions, d'après l'XP des joueurs sur le sujet. */
public record DrawRules(int mediumXp, int hardXp, int expertXp) implements ValueObject {

    public static final DrawRules STANDARD = new DrawRules(300, 1_000, 2_500);

    public Difficulty difficulty(long xp) {
        if (xp >= expertXp) {
            return Difficulty.EXPERT;
        }
        if (xp >= hardXp) {
            return Difficulty.HARD;
        }
        return xp >= mediumXp ? Difficulty.MEDIUM : Difficulty.EASY;
    }

    /** Aucun des deux n'a encore joué ce sujet. */
    public Difficulty unknown() {
        return Difficulty.MEDIUM;
    }
}
