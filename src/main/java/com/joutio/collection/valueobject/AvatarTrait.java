package com.joutio.collection.valueobject;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;

/** Une valeur d'un trait qui se débloque, dans un style. Toute valeur absente d'ici est libre. */
@Getter
public enum AvatarTrait {
    MICAH_ROUND_GLASSES(Cosmetic.MICAH_ROUND_GLASSES_TRAIT, AvatarStyle.MICAH, "glasses", "round"),
    MICAH_SQUARE_GLASSES(Cosmetic.MICAH_SQUARE_GLASSES_TRAIT, AvatarStyle.MICAH, "glasses", "square");

    private final Cosmetic cosmetic;
    private final AvatarStyle style;
    private final String trait;
    private final String value;

    AvatarTrait(Cosmetic cosmetic, AvatarStyle style, String trait, String value) {
        this.cosmetic = cosmetic;
        this.style = style;
        this.trait = trait;
        this.value = value;
    }

    public static Optional<AvatarTrait> of(Cosmetic cosmetic) {
        return Arrays.stream(values()).filter(it -> it.cosmetic == cosmetic).findFirst();
    }

    public boolean wornBy(Avatar avatar) {
        return avatar.style() == style && value.equals(avatar.traits().get(trait));
    }
}
