package com.joutio.collection.valueobject;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.collection.valueobject.Unlock.BadgeUnlock;
import java.util.Arrays;
import java.util.List;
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

    /** L'écran de résultat annonce un seul cosmétique par badge. */
    @Test
    void aLevelGivesAtMostOneCosmetic() {
        List<BadgeUnlock> badges = Arrays.stream(Cosmetic.values()).flatMap(it -> it.getUnlocks().stream()).filter(BadgeUnlock.class::isInstance).map(BadgeUnlock.class::cast).toList();
        assertThat(badges).doesNotHaveDuplicates();
        assertThat(badges).allSatisfy(it -> assertThat(Cosmetic.givenBy(it.level())).hasSize(1));
    }
}
