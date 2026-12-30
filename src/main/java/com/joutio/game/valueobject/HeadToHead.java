package com.joutio.game.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Les duels terminés entre deux joueurs, vus par le premier. */
public record HeadToHead(int played, int wins, int losses, int draws) implements ValueObject {}
