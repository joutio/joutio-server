package com.joutio.screen.view;

import com.joutio.collection.valueobject.AvatarTrait;
import com.joutio.collection.valueobject.Cosmetic;
import org.jspecify.annotations.Nullable;

/** Le trait qu'ouvre un cosmétique : `{ style: MICAH, trait: glasses, value: round }`. */
public record AvatarTraitItem(PlayerAvatar.Style style, String trait, String value) {

    public static @Nullable AvatarTraitItem of(Cosmetic cosmetic) {
        return AvatarTrait.of(cosmetic)
                .map(it -> new AvatarTraitItem(PlayerAvatar.Style.valueOf(it.getStyle().name()), it.getTrait(), it.getValue()))
                .orElse(null);
    }
}
