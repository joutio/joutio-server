package com.joutio.player.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record FollowIdentifier(UUID id) implements Identifier {}
