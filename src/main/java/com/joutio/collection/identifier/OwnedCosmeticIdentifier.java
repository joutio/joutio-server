package com.joutio.collection.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record OwnedCosmeticIdentifier(UUID id) implements Identifier {}
