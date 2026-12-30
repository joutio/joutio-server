package com.joutio.media.valueobject;

import java.util.List;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Une page du stockage, et le curseur de la suivante. */
public record StoredPage(List<StoredObject> objects, @Nullable String nextCursor) implements ValueObject {}
