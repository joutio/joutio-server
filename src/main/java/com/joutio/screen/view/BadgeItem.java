package com.joutio.screen.view;

import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeFamily;
import com.joutio.progression.valueobject.BadgeMetric;
import com.joutio.progression.valueobject.BadgeRung;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.BadgeType;
import org.jspecify.annotations.Nullable;

/**
 * Un palier de badge débloqué : le badge, son critère (`target` de `metric`) et le palier suivant de son échelle, que le client
 * n'a pas à connaître. `next` est absent d'un exploit et du dernier palier.
 */
public record BadgeItem(Badge code, BadgeType type, BadgeFamily family, BadgeTier tier, BadgeMetric metric, int target,
                        @Nullable NextBadgeItem next) {

    public static BadgeItem of(BadgeRung rung) {
        Badge badge = rung.badge();
        NextBadgeItem next = badge.tierAfter(rung.tier()).map(tier -> new NextBadgeItem(tier, badge.target(tier))).orElse(null);
        return new BadgeItem(badge, badge.type(), badge.family(), rung.tier(), badge.metric(), rung.target(), next);
    }
}
