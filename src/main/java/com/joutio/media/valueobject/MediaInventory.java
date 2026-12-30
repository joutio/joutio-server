package com.joutio.media.valueobject;

import java.util.List;
import org.jmolecules.ddd.types.ValueObject;

/** Tout le stockage ; {@code truncated} quand le parcours s'est arrêté avant la fin. */
public record MediaInventory(List<AdminMediaObject> objects, boolean truncated) implements ValueObject {}
