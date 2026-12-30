package com.joutio.identity.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

public record AccountIdentifier(UUID id) implements Identifier {

    /** Le compte « Joutio » : il joue les entraînements, possède les sujets officiels et signe les décisions automatiques. */
    public static final AccountIdentifier SYSTEM = new AccountIdentifier(UUID.fromString("0ada9a20-2198-4014-9ed0-57d0cc82fb42"));
}
