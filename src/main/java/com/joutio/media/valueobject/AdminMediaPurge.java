package com.joutio.media.valueobject;

import org.jmolecules.ddd.types.ValueObject;

public record AdminMediaPurge(int deletedObjects, int deletedAssets, int skippedReferenced) implements ValueObject {}
