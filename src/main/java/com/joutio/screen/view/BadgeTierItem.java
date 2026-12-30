package com.joutio.screen.view;

import com.joutio.progression.valueobject.BadgeTier;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Un palier d'un badge : sa cible et, s'il est acquis, sa date. */
public record BadgeTierItem(BadgeTier tier, int target, @Nullable Instant earnedAt) {}
