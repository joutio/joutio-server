package com.joutio.presence.identifier;

import java.util.UUID;
import org.jmolecules.ddd.types.Identifier;

/** Le numéro de session que Spring donne à la connexion. */
public record ConnectionIdentifier(UUID id) implements Identifier {}
