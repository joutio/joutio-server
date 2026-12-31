package com.joutio.collection.valueobject;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class CosmeticTests {

    @Test
    void eachUnlockOpensItsCosmetic() {
        assertThat(Cosmetic.CLAP_EMOTE.usable(false, Set.of())).isTrue();
        assertThat(Cosmetic.ROCKET_EMOTE.usable(true, Set.of())).isFalse();
        assertThat(Cosmetic.ROCKET_EMOTE.usable(false, Set.of(Cosmetic.ROCKET_EMOTE))).isTrue();
        assertThat(Cosmetic.LORELEI_AVATAR.usable(false, Set.of())).isFalse();
        assertThat(Cosmetic.LORELEI_AVATAR.usable(true, Set.of())).isTrue();
    }

    @Test
    void whatIsFreeIsNeverEarnedNorLent() {
        assertThat(Cosmetic.values()).filteredOn(Cosmetic::free).allSatisfy(it -> assertThat(it.getUnlocks()).hasSize(1));
    }

    @Test
    void eachStyleAndTraitCosmeticOpensOne() {
        assertThat(Cosmetic.values()).filteredOn(it -> it.getType() == CosmeticType.AVATAR_STYLE).allSatisfy(it -> assertThat(AvatarStyle.of(it)).isPresent());
        assertThat(Cosmetic.values()).filteredOn(it -> it.getType() == CosmeticType.AVATAR_TRAIT).allSatisfy(it -> assertThat(AvatarTrait.of(it)).isPresent());
    }
}
