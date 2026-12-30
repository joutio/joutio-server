package com.joutio.player.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record BlockIdentifier(UUID id) implements Identifier {}
