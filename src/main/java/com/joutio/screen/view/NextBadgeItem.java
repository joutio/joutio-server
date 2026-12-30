package com.joutio.screen.view;

import com.joutio.progression.valueobject.BadgeTier;

/** Le palier suivant d'une échelle de badges et la cible à atteindre. */
public record NextBadgeItem(BadgeTier tier, int target) {}
