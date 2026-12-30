package com.joutio.game.valueobject;

import com.joutio.player.identifier.PlayerIdentifier;
import java.util.Set;
import org.jmolecules.ddd.types.ValueObject;

/** Un mot cherché dans des parties, sans accents ni casse, et les adversaires dont le pseudonyme le contient. */
public record GameWord(String word, Set<PlayerIdentifier> opponents) implements ValueObject {

    public GameWord {
        opponents = Set.copyOf(opponents);
    }
}
