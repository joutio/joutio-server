package com.joutio.game.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Ce qu'un joueur a fait dans une partie : ses points, ses bonnes réponses, celles en moins de 3 s, celles sur une image. */
public record DuelTally(int score, int correct, int fast, int illustrated) implements ValueObject {}
