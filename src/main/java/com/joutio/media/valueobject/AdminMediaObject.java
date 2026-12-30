package com.joutio.media.valueobject;

import com.joutio.identity.identifier.AccountIdentifier;
import java.time.Instant;
import java.util.List;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Un objet du stockage, les lignes qui le désignent et le nombre de ses affichages. */
public record AdminMediaObject(String key, String origin, String url, long sizeBytes, Instant lastModified, int assetCount,
                               List<AccountIdentifier> uploaders, @Nullable Long referenceCount) implements ValueObject {}
