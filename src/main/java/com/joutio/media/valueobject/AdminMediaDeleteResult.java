package com.joutio.media.valueobject;

import org.jmolecules.ddd.types.ValueObject;

public record AdminMediaDeleteResult(int deletedObjects, int deletedAssets) implements ValueObject {}
