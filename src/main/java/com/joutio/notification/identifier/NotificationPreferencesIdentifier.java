package com.joutio.notification.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record NotificationPreferencesIdentifier(UUID id) implements Identifier {}
