package com.joutio.media.valueobject;

import com.joutio.identity.identifier.AccountIdentifier;
import org.jmolecules.ddd.types.ValueObject;

public record AdminMediaUsage(AccountIdentifier uploadedBy, long assetCount, long bytes) implements ValueObject {}
