package com.joutio.notification.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record NotificationIdentifier(UUID id) implements Identifier {}
