package com.joutio.collection.valueobject;

import com.joutio.collection.valueobject.Unlock.BadgeUnlock;
import com.joutio.collection.valueobject.Unlock.FreeUnlock;
import com.joutio.collection.valueobject.Unlock.PremiumUnlock;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeLevel;
import com.joutio.progression.valueobject.BadgeTier;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import lombok.Getter;

/** Le catalogue : chaque cosmétique et toutes les façons de le débloquer. */
@Getter
public enum Cosmetic {
    BASE_AVATAR(CosmeticType.AVATAR_STYLE, new FreeUnlock()),
    MICAH_AVATAR(CosmeticType.AVATAR_STYLE, new BadgeUnlock(new BadgeLevel(Badge.ASSIDUITY, BadgeTier.BRONZE)), new PremiumUnlock()),
    LORELEI_AVATAR(CosmeticType.AVATAR_STYLE, new PremiumUnlock()),
    NOTIONISTS_AVATAR(CosmeticType.AVATAR_STYLE, new PremiumUnlock()),

    MICAH_ROUND_GLASSES_TRAIT(CosmeticType.AVATAR_TRAIT, new BadgeUnlock(new BadgeLevel(Badge.VISION, BadgeTier.BRONZE))),
    MICAH_SQUARE_GLASSES_TRAIT(CosmeticType.AVATAR_TRAIT, new BadgeUnlock(new BadgeLevel(Badge.PRECISION, BadgeTier.BRONZE))),

    CLAP_EMOTE(CosmeticType.EMOTE, new FreeUnlock()),
    FIRE_EMOTE(CosmeticType.EMOTE, new FreeUnlock()),
    LAUGH_EMOTE(CosmeticType.EMOTE, new FreeUnlock()),
    OUCH_EMOTE(CosmeticType.EMOTE, new FreeUnlock()),
    GG_EMOTE(CosmeticType.EMOTE, new FreeUnlock()),
    WAVE_EMOTE(CosmeticType.EMOTE, new FreeUnlock()),
    READY_EMOTE(CosmeticType.EMOTE, new BadgeUnlock(new BadgeLevel(Badge.CHALLENGES, BadgeTier.BRONZE))),
    COOL_EMOTE(CosmeticType.EMOTE, new BadgeUnlock(new BadgeLevel(Badge.SERIES, BadgeTier.BRONZE))),
    HEART_EMOTE(CosmeticType.EMOTE, new BadgeUnlock(new BadgeLevel(Badge.SOCIAL, BadgeTier.BRONZE))),
    WINK_EMOTE(CosmeticType.EMOTE, new BadgeUnlock(new BadgeLevel(Badge.SPEED, BadgeTier.ARGENT))),
    STAR_EMOTE(CosmeticType.EMOTE, new BadgeUnlock(new BadgeLevel(Badge.MASTER, BadgeTier.ARGENT))),
    ROCKET_EMOTE(CosmeticType.EMOTE, new BadgeUnlock(new BadgeLevel(Badge.DUELIST, BadgeTier.OR))),
    SKULL_EMOTE(CosmeticType.EMOTE, new BadgeUnlock(new BadgeLevel(Badge.PERFECT, BadgeTier.OR))),
    CROWN_EMOTE(CosmeticType.EMOTE, new BadgeUnlock(new BadgeLevel(Badge.WINNER, BadgeTier.PLATINE)));

    private final CosmeticType type;
    private final List<Unlock> unlocks;

    Cosmetic(CosmeticType type, Unlock... unlocks) {
        this.type = type;
        this.unlocks = List.of(unlocks);
    }

    /** Ce que donne ce palier de badge. */
    public static List<Cosmetic> givenBy(BadgeLevel level) {
        return Arrays.stream(values()).filter(cosmetic -> cosmetic.unlocks.contains(new BadgeUnlock(level))).toList();
    }

    /** Un badge le donne : il peut se gagner. */
    public boolean earnable() {
        return unlocks.stream().anyMatch(BadgeUnlock.class::isInstance);
    }

    /** Offert à tous : ni à gagner, ni à posséder. */
    public boolean free() {
        return unlocks.contains(new FreeUnlock());
    }

    /** Offert à tous, possédé, ou prêté par Premium. */
    public boolean usable(boolean premium, Set<Cosmetic> owned) {
        return free() || owned.contains(this) || premium && unlocks.contains(new PremiumUnlock());
    }

    public CosmeticState state(boolean premium, Set<Cosmetic> owned) {
        if (usable(premium, owned)) {
            return CosmeticState.AVAILABLE;
        }
        return earnable() ? CosmeticState.REWARD_LOCKED : CosmeticState.PREMIUM_LOCKED;
    }
}
