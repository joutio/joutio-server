package com.joutio.screen.view;

import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeFamily;
import com.joutio.progression.valueobject.BadgeMetric;
import com.joutio.progression.valueobject.BadgeStanding;
import com.joutio.progression.valueobject.BadgeType;
import java.util.List;

/** Un badge et où en est le joueur : la valeur de son compteur et ses paliers, du plus bas au plus haut. */
public record BadgeCollectionItem(Badge code, BadgeType type, BadgeFamily family, BadgeMetric metric, int current,
                                  List<BadgeTierItem> tiers) {

    public static BadgeCollectionItem of(BadgeStanding standing) {
        Badge badge = standing.badge();
        List<BadgeTierItem> tiers = badge.tiers().stream()
                .map(tier -> new BadgeTierItem(tier, badge.target(tier), standing.earned().get(tier)))
                .toList();
        return new BadgeCollectionItem(badge, badge.type(), badge.family(), badge.metric(), standing.current(), tiers);
    }
}
