package com.joutio.game.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record GameIdentifier(UUID id) implements Identifier {}
