package com.joutio.chat.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record ChatIdentifier(UUID id) implements Identifier {}
