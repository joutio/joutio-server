package com.joutio.moderation.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record QuestionReportIdentifier(UUID id) implements Identifier {}
