package com.joutio.progression.valueobject;

import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.ValueObject;

/** Un palier de badge et l'article qu'il donne. */
public record BadgeReward(BadgeRung rung, Article article) implements ValueObject {

    private static final List<BadgeReward> ALL = List.of(
            new BadgeReward(new BadgeRung(Badge.ASSIDUITY, BadgeTier.BRONZE), Article.MICAH_AVATAR));

    public static List<BadgeReward> of(BadgeRung rung) {
        return ALL.stream().filter(reward -> reward.rung().equals(rung)).toList();
    }

    /** Vide pour un article qu'aucun badge ne donne. */
    public static Optional<BadgeReward> giving(Article article) {
        return ALL.stream().filter(reward -> reward.article() == article).findFirst();
    }
}
