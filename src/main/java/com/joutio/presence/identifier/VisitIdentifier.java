package com.joutio.presence.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record VisitIdentifier(UUID id) implements Identifier {}
