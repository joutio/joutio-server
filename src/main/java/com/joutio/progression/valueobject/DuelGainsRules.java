package com.joutio.progression.valueobject;

/** Combien de duels par jour contre le même adversaire font bouger l'Elo. */
public interface DuelGainsRules {

    DuelGainsRules STANDARD = new StandardDuelGainsRules();

    boolean rated(long alreadyRatedToday);
}
