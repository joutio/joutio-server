package com.joutio.identity.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record SignInIdentifier(UUID id) implements Identifier {}
