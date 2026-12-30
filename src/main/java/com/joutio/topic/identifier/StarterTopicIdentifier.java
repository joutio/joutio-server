package com.joutio.topic.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record StarterTopicIdentifier(UUID id) implements Identifier {}
