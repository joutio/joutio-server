package com.joutio.player.valueobject;

import com.joutio.player.problem.PlayerProblem.BioEmpty;
import com.joutio.player.problem.PlayerProblem.BioTooLong;
import org.jmolecules.ddd.types.ValueObject;

/** La présentation du joueur : 1 à 300 caractères. */
public record Bio(String bio) implements ValueObject {

    public Bio {
        bio = bio.trim();
        if (bio.isEmpty()) {
            throw new BioEmpty();
        }
        if (bio.length() > 300) {
            throw new BioTooLong();
        }
    }
}
