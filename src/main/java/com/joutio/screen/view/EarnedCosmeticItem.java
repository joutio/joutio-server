package com.joutio.screen.view;

import com.joutio.collection.valueobject.AvatarStyle;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.collection.valueobject.CosmeticType;
import org.jspecify.annotations.Nullable;

/**
 * Un cosmétique qu'un palier de badge ajoute au Coffre, et ce qu'il ouvre.
 *
 * @param avatarStyle le style qu'il ouvre, pour un {@code AVATAR_STYLE}
 * @param avatarTrait la valeur du trait qu'il ouvre, pour un {@code AVATAR_TRAIT}
 */
public record EarnedCosmeticItem(Cosmetic code, CosmeticType type, PlayerAvatar.@Nullable Style avatarStyle, @Nullable AvatarTraitItem avatarTrait) {

    static EarnedCosmeticItem of(Cosmetic cosmetic) {
        return new EarnedCosmeticItem(
                cosmetic,
                cosmetic.getType(),
                AvatarStyle.of(cosmetic).map(it -> PlayerAvatar.Style.valueOf(it.name())).orElse(null),
                AvatarTraitItem.of(cosmetic));
    }
}
