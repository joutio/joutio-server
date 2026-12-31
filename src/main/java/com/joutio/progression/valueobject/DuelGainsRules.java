package com.joutio.progression.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Combien de duels par jour contre le même adversaire font bouger l'Elo. */
public record DuelGainsRules(int ratedDuelsADay) implements ValueObject {

    public static final DuelGainsRules STANDARD = new DuelGainsRules(2);

    public boolean rated(long alreadyRatedToday) {
        return alreadyRatedToday < ratedDuelsADay;
    }
}
