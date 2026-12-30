package com.joutio.notification.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record PushDeviceIdentifier(UUID id) implements Identifier {}
