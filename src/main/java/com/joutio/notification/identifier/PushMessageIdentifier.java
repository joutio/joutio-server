package com.joutio.notification.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record PushMessageIdentifier(UUID id) implements Identifier {}
