package com.joutio.topic.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record TopicMemberIdentifier(UUID id) implements Identifier {}
