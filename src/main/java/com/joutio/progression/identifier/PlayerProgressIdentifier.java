package com.joutio.progression.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record PlayerProgressIdentifier(UUID id) implements Identifier {}
