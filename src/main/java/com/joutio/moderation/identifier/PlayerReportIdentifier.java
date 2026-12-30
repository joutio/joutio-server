package com.joutio.moderation.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record PlayerReportIdentifier(UUID id) implements Identifier {}
