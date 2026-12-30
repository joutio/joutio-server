package com.joutio.identity.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record OneTimeCodeIdentifier(UUID id) implements Identifier {}
