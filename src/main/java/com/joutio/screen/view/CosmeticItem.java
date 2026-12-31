package com.joutio.screen.view;

import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.collection.valueobject.CosmeticType;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeFamily;
import com.joutio.progression.valueobject.BadgeMetric;
import com.joutio.progression.valueobject.BadgeTier;
import com.joutio.progression.valueobject.BadgeType;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Un cosmétique du catalogue, vu par le joueur.
 *
 * @param avatarStyle le style qu'il ouvre, pour un {@code AVATAR_STYLE}
 * @param avatarTrait la valeur du trait qu'il ouvre, pour un {@code AVATAR_TRAIT}
 * @param acquiredAt  la date du gain, {@code null} tant qu'il n'est pas possédé
 * @param unlocks     les façons de le débloquer
 * @param usable      offert à tous, possédé, ou prêté par Premium
 */
public record CosmeticItem(Cosmetic code, CosmeticType type, PlayerAvatar.@Nullable Style avatarStyle, @Nullable AvatarTraitItem avatarTrait,
                          @Nullable Instant acquiredAt, List<Unlock> unlocks, boolean usable) {

    public enum UnlockType {
        FREE,
        BADGE,
        PREMIUM
    }

    /** Offert à tous, donné par un badge ou prêté par Premium. `condition` : pour un badge seulement. */
    public record Unlock(UnlockType type, @Nullable Condition condition) {}

    /** Le palier à atteindre et où en est le joueur, plafonné à la cible. */
    public record Condition(Badge code, BadgeType type, BadgeFamily family, BadgeTier tier, BadgeMetric metric, int target, int progress) {}
}
