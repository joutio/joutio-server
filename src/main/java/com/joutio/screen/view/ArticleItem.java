package com.joutio.screen.view;

import com.joutio.progression.valueobject.Article;
import com.joutio.progression.valueobject.ArticleOrigin;
import com.joutio.progression.valueobject.ArticleType;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeFamily;
import com.joutio.progression.valueobject.BadgeMetric;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.BadgeType;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Un article du catalogue, vu par le joueur.
 *
 * @param avatarStyle  le style qu'il ouvre, pour un {@code AVATAR_STYLE}
 * @param acquisitions d'où il vient, la plus ancienne d'abord ; vide tant qu'il n'est pas possédé
 * @param condition    le badge qui le donne, {@code null} si aucun ne le donne
 * @param usable       possédé, ou prêté par Premium
 */
public record ArticleItem(Article code, ArticleType type, PlayerAvatar.@Nullable Style avatarStyle, List<Acquisition> acquisitions,
                          @Nullable Condition condition, boolean usable) {

    public record Acquisition(ArticleOrigin origin, Instant acquiredAt) {}

    /** Le palier à atteindre et où en est le joueur, plafonné à la cible. */
    public record Condition(Badge code, BadgeType type, BadgeFamily family, BadgeTier tier, BadgeMetric metric, int target, int progress) {}
}
