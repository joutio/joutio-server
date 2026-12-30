package com.joutio.matchmaking.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record ChallengeIdentifier(UUID id) implements Identifier {}
