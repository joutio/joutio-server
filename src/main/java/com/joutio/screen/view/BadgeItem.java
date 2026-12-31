package com.joutio.screen.view;

import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeFamily;
import com.joutio.progression.valueobject.BadgeLevel;
import com.joutio.progression.valueobject.BadgeMetric;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.BadgeType;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Un palier de badge débloqué : le badge, son critère (`target` de `metric`) et le palier suivant de son échelle, que le client
 * n'a pas à connaître. `next` est absent d'un exploit et du dernier palier. `cosmetics` : ce que ce palier ajoute au Coffre.
 */
public record BadgeItem(Badge code, BadgeType type, BadgeFamily family, BadgeTier tier, BadgeMetric metric, int target,
                        @Nullable NextBadgeItem next, List<EarnedCosmeticItem> cosmetics) {

    public static BadgeItem of(BadgeLevel level) {
        Badge badge = level.badge();
        NextBadgeItem next = badge.tierAfter(level.tier()).map(tier -> new NextBadgeItem(tier, badge.target(tier))).orElse(null);
        return new BadgeItem(badge, badge.type(), badge.family(), level.tier(), badge.metric(), level.target(), next, Cosmetic.givenBy(level).stream().map(EarnedCosmeticItem::of).toList());
    }
}
