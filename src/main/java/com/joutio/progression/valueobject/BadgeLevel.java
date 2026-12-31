package com.joutio.progression.valueobject;

import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.jmolecules.ddd.types.ValueObject;

/** Un badge à l'un de ses paliers : ce qu'un joueur acquiert. Dans l'ordre du catalogue, puis des paliers. */
public record BadgeLevel(@Enumerated(EnumType.STRING) Badge badge, @Enumerated(EnumType.STRING) BadgeTier tier)
        implements ValueObject, Comparable<BadgeLevel> {

    public BadgeLevel {
        if (!badge.tiers().contains(tier)) {
            throw new IllegalArgumentException("The badge " + badge + " has no tier " + tier);
        }
    }

    /** Le premier palier d'un badge : le seul, pour un exploit. */
    public static BadgeLevel first(Badge badge) {
        return new BadgeLevel(badge, badge.tiers().getFirst());
    }

    /** La cible du compteur à ce palier. */
    public int target() {
        return badge.target(tier);
    }

    @Override
    public int compareTo(BadgeLevel other) {
        int byBadge = badge.compareTo(other.badge);
        return byBadge != 0 ? byBadge : tier.compareTo(other.tier);
    }
}
