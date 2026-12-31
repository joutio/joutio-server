package com.joutio.progression.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record PlayerRatingIdentifier(UUID id) implements Identifier {}
