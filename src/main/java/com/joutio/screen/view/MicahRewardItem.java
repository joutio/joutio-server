package com.joutio.screen.view;

import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.BadgeType;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * La récompense Micah : le palier de badge qui la débloque, la progression vers lui (plafonnée à la cible), la date s'il est
 * acquis, débloquée ou non, portée ou non.
 */
public record MicahRewardItem(Badge code, BadgeType type, BadgeTier tier, int target, int progress, @Nullable Instant earnedAt,
                              boolean unlocked, boolean worn) {}
