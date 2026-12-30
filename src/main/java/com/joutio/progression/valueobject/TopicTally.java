package com.joutio.progression.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Les sujets d'un joueur en deux nombres : l'XP du mieux maîtrisé, et combien lui ont rapporté de l'XP. */
public record TopicTally(int best, int played) implements ValueObject {}
