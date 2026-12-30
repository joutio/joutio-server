package com.joutio.progression.valueobject;

/** Le style d'un avatar. {@code MICAH} s'ouvre par le badge d'assiduité bronze ou le Premium, les deux derniers par le Premium. */
public enum AvatarStyle {
    BASE,
    MICAH,
    LORELEI,
    NOTIONISTS;

    public AvatarStyleState state(boolean premium, boolean micahUnlocked) {
        return switch (this) {
            case BASE -> AvatarStyleState.AVAILABLE;
            case MICAH -> premium || micahUnlocked ? AvatarStyleState.AVAILABLE : AvatarStyleState.REWARD_LOCKED;
            case LORELEI, NOTIONISTS -> premium ? AvatarStyleState.AVAILABLE : AvatarStyleState.PREMIUM_LOCKED;
        };
    }
}
