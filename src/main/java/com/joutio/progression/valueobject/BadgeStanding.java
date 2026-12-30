package com.joutio.progression.valueobject;

import java.time.Instant;
import java.util.Map;
import org.jmolecules.ddd.types.ValueObject;

/** Où en est un joueur sur un badge : la valeur de son compteur et la date de chaque palier acquis. */
public record BadgeStanding(Badge badge, int current, Map<BadgeTier, Instant> earned) implements ValueObject {}
