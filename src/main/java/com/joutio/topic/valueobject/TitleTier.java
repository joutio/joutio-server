package com.joutio.topic.valueobject;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** Les sept paliers de maîtrise d'un sujet, du plus bas au plus haut, et l'XP qui les ouvre. */
@Getter
@RequiredArgsConstructor
public enum TitleTier {
    FER(0), BRONZE(500), ARGENT(1_500), OR(4_000), PLATINE(9_000), EMERAUDE(21_000), DIAMANT(45_000);

    private final int xp;

    /** Le palier atteint avec cette XP ; un sujet jamais joué est au fer. */
    public static TitleTier of(int xp) {
        TitleTier reached = FER;
        for (TitleTier tier : values()) {
            if (xp >= tier.xp) {
                reached = tier;
            }
        }
        return reached;
    }

    /** Le palier suivant, aucun après le diamant. */
    public @Nullable TitleTier next() {
        return this == DIAMANT ? null : values()[ordinal() + 1];
    }

    /** L'avancée vers le palier suivant, de 0 à 100 ; 100 au dernier. */
    public int progressPercent(int topicXp) {
        TitleTier next = next();
        if (next == null) {
            return 100;
        }
        if (topicXp <= xp) {
            return 0;
        }
        return (int) Math.min(100, (long) (topicXp - xp) * 100 / (next.xp - xp));
    }

    /** L'XP qui manque avant le palier suivant, 0 au dernier. */
    public int remainingXp(int topicXp) {
        TitleTier next = next();
        return next == null ? 0 : Math.max(0, next.xp - topicXp);
    }
}
