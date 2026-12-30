package com.joutio.media.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record MediaAssetIdentifier(UUID id) implements Identifier {}
