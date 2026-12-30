package com.joutio.media.valueobject;

import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Un objet du stockage. */
public record StoredObject(String key, long sizeBytes, Instant lastModified) implements ValueObject {}
