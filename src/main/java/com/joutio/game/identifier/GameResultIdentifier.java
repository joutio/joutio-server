package com.joutio.game.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record GameResultIdentifier(UUID id) implements Identifier {}
