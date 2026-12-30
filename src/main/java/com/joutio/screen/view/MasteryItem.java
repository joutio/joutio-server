package com.joutio.screen.view;

import com.joutio.topic.valueobject.TitleTier;
import org.jspecify.annotations.Nullable;

/** La maîtrise d'un joueur dans un sujet : son XP, son palier et le chemin vers le suivant. */
public record MasteryItem(int xp, TitleTier tier, @Nullable TitleTier nextTier, int progressPercent, int remainingXp) {

    public static MasteryItem of(int xp) {
        TitleTier tier = TitleTier.of(xp);
        return new MasteryItem(xp, tier, tier.next(), tier.progressPercent(xp), tier.remainingXp(xp));
    }
}
