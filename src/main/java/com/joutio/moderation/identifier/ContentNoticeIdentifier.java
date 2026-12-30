package com.joutio.moderation.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record ContentNoticeIdentifier(UUID id) implements Identifier {}
