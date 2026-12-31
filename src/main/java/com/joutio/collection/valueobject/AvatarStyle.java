package com.joutio.collection.valueobject;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/** Le style d'un avatar : il se porte quand son cosmétique est utilisable. */
public enum AvatarStyle {
    BASE(Cosmetic.BASE_AVATAR),
    MICAH(Cosmetic.MICAH_AVATAR),
    LORELEI(Cosmetic.LORELEI_AVATAR),
    NOTIONISTS(Cosmetic.NOTIONISTS_AVATAR);

    private final Cosmetic cosmetic;

    AvatarStyle(Cosmetic cosmetic) {
        this.cosmetic = cosmetic;
    }

    public static Optional<AvatarStyle> of(Cosmetic cosmetic) {
        return Arrays.stream(values()).filter(style -> style.cosmetic == cosmetic).findFirst();
    }

    public AvatarStyleState state(boolean premium, Set<Cosmetic> owned) {
        if (cosmetic.usable(premium, owned)) {
            return AvatarStyleState.AVAILABLE;
        }
        return cosmetic.earnable() ? AvatarStyleState.REWARD_LOCKED : AvatarStyleState.PREMIUM_LOCKED;
    }
}
