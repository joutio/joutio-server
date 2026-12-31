package com.joutio.chat.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record ChatMessageIdentifier(UUID id) implements Identifier {}
