package com.joutio.collection.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.collection.event.LoadoutEvent.PlayerAvatarTakenOff;
import com.joutio.collection.event.LoadoutEvent.PlayerAvatarWorn;
import com.joutio.collection.event.LoadoutEvent.PlayerTitleTakenOff;
import com.joutio.collection.event.LoadoutEvent.PlayerTitleWorn;
import com.joutio.collection.valueobject.Avatar;
import com.joutio.collection.valueobject.AvatarStyle;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.collection.valueobject.CosmeticState;
import com.joutio.collection.valueobject.WornTitle;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.problem.Problem;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class LoadoutTests {

    static final Avatar BASE = new Avatar(AvatarStyle.BASE, Map.of());
    static final Avatar MICAH = new Avatar(AvatarStyle.MICAH, Map.of("hair", "full", "hairColor", "#e6a57e"));
    static final Avatar LORELEI = new Avatar(AvatarStyle.LORELEI, Map.of());
    static final Avatar NOTIONISTS = new Avatar(AvatarStyle.NOTIONISTS, Map.of());

    static final Set<Cosmetic> OWNED = Set.of(Cosmetic.MICAH_AVATAR);

    final Loadout loadout = new Loadout(new PlayerIdentifier(UUID.randomUUID()));
    final TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());

    Collection<Object> events() {
        Collection<Object> events = ReflectionTestUtils.invokeMethod(loadout, "domainEvents");
        return events;
    }

    void forgetEvents() {
        ReflectionTestUtils.invokeMethod(loadout, "clearDomainEvents");
    }

    void refused(ThrowingCallable action, String type, int status) {
        assertThatThrownBy(action).isInstanceOfSatisfying(Problem.class, problem -> {
            assertThat(problem.getBody().getType().toString()).isEqualTo("urn:joutio:" + type);
            assertThat(problem.getStatusCode().value()).isEqualTo(status);
        });
    }

    @Test
    void eachStyleHasItsCondition() {
        assertThat(AvatarStyle.values()).containsExactly(AvatarStyle.BASE, AvatarStyle.MICAH, AvatarStyle.LORELEI, AvatarStyle.NOTIONISTS);
        assertThat(AvatarStyle.BASE.state(false, Set.of())).isEqualTo(CosmeticState.AVAILABLE);
        assertThat(AvatarStyle.MICAH.state(false, Set.of())).isEqualTo(CosmeticState.REWARD_LOCKED);
        assertThat(AvatarStyle.MICAH.state(false, OWNED)).isEqualTo(CosmeticState.AVAILABLE);
        assertThat(AvatarStyle.MICAH.state(true, Set.of())).isEqualTo(CosmeticState.AVAILABLE);
        assertThat(AvatarStyle.LORELEI.state(true, Set.of())).isEqualTo(CosmeticState.AVAILABLE);
        assertThat(AvatarStyle.LORELEI.state(false, Set.of(Cosmetic.LORELEI_AVATAR))).isEqualTo(CosmeticState.AVAILABLE);
        assertThat(AvatarStyle.LORELEI.state(false, OWNED)).isEqualTo(CosmeticState.PREMIUM_LOCKED);
        assertThat(AvatarStyle.NOTIONISTS.state(false, OWNED)).isEqualTo(CosmeticState.PREMIUM_LOCKED);

        loadout.wearAvatar(BASE, false, Set.of());
        refused(() -> loadout.wearAvatar(MICAH, false, Set.of()), "authorization:articleLocked", 403);
        refused(() -> loadout.wearAvatar(LORELEI, false, OWNED), "authorization:premiumRequired", 403);
        refused(() -> loadout.wearAvatar(NOTIONISTS, false, OWNED), "authorization:premiumRequired", 403);
        loadout.wearAvatar(MICAH, false, OWNED);
        loadout.wearAvatar(LORELEI, true, Set.of());
        loadout.wearAvatar(NOTIONISTS, true, Set.of());
        assertThat(loadout.avatar()).contains(NOTIONISTS);
    }

    @Test
    void aTraitToUnlockIsRefusedUntilEarned() {
        Avatar round = new Avatar(AvatarStyle.MICAH, Map.of("glasses", "round", "hair", "full"));
        Avatar square = new Avatar(AvatarStyle.MICAH, Map.of("glasses", "square"));
        refused(() -> loadout.wearAvatar(round, false, OWNED), "authorization:articleLocked", 403);
        refused(() -> loadout.wearAvatar(round, true, Set.of(Cosmetic.MICAH_SQUARE_GLASSES_TRAIT)), "authorization:articleLocked", 403);
        refused(() -> loadout.wearAvatar(round, false, Set.of(Cosmetic.MICAH_ROUND_GLASSES_TRAIT)), "authorization:articleLocked", 403);
        assertThat(loadout.avatar()).isEmpty();

        loadout.wearAvatar(round, false, Set.of(Cosmetic.MICAH_AVATAR, Cosmetic.MICAH_ROUND_GLASSES_TRAIT));
        assertThat(loadout.avatar()).contains(round);
        loadout.wearAvatar(square, true, Set.of(Cosmetic.MICAH_SQUARE_GLASSES_TRAIT));
        assertThat(loadout.avatar()).contains(square);
    }

    @Test
    void theOtherTraitsAreFree() {
        loadout.wearAvatar(new Avatar(AvatarStyle.MICAH, Map.of("glasses", "none")), false, OWNED);
        Avatar sameValueElsewhere = new Avatar(AvatarStyle.LORELEI, Map.of("glasses", "round"));
        loadout.wearAvatar(sameValueElsewhere, true, Set.of());
        assertThat(loadout.avatar()).contains(sameValueElsewhere);
    }

    @Test
    void onlyALentAvatarIsReturned() {
        loadout.returnLentAvatar(false, Set.of());
        loadout.wearAvatar(BASE, false, Set.of()).returnLentAvatar(false, Set.of());
        assertThat(loadout.avatar()).contains(BASE);
        loadout.wearAvatar(MICAH, false, OWNED).returnLentAvatar(false, OWNED);
        assertThat(loadout.avatar()).contains(MICAH);
        loadout.wearAvatar(LORELEI, true, Set.of()).returnLentAvatar(true, Set.of());
        assertThat(loadout.avatar()).contains(LORELEI);

        forgetEvents();
        loadout.returnLentAvatar(false, OWNED);
        assertThat(loadout.avatar()).isEmpty();
        assertThat(events()).hasExactlyElementsOfTypes(PlayerAvatarTakenOff.class);

        loadout.wearAvatar(MICAH, true, Set.of()).returnLentAvatar(false, Set.of());
        assertThat(loadout.avatar()).isEmpty();
    }

    @Test
    void invalidTraitsAreRefused() {
        Map<String, String> tooMany = IntStream.range(0, 33).boxed().collect(Collectors.toMap(it -> "trait" + it, it -> "a"));
        Map<String, String> noValue = new HashMap<>();
        noValue.put("hair", null);
        refused(() -> new Avatar(AvatarStyle.BASE, tooMany), "profile:avatarTraitsInvalid", 400);
        refused(() -> new Avatar(AvatarStyle.BASE, noValue), "profile:avatarTraitsInvalid", 400);
        for (String name : new String[] {"", "Hair", "1hair", "hair-color", "a".repeat(33)}) {
            refused(() -> new Avatar(AvatarStyle.BASE, Map.of(name, "a")), "profile:avatarTraitsInvalid", 400);
        }
        for (String value : new String[] {"", "#", "a b", "##a", "a".repeat(33)}) {
            refused(() -> new Avatar(AvatarStyle.BASE, Map.of("hair", value)), "profile:avatarTraitsInvalid", 400);
        }
        Map<String, String> atTheLimit = IntStream.range(0, 32).boxed().collect(Collectors.toMap(it -> "trait" + it, it -> "#" + "a".repeat(32)));
        assertThat(new Avatar(AvatarStyle.BASE, atTheLimit).traits()).hasSize(32);
        assertThat(new Avatar(AvatarStyle.BASE, Map.of("a".repeat(32), "A_1")).traits()).hasSize(1);
    }

    @Test
    void aTitleMustBeEarned() {
        WornTitle gold = new WornTitle(topic, TitleTier.OR);
        assertThatThrownBy(() -> loadout.wearTitle(gold, Set.of())).isInstanceOfSatisfying(Problem.class, problem -> {
            assertThat(problem.getBody().getType().toString()).isEqualTo("urn:joutio:profile:titleNotEarned");
            assertThat(problem.getStatusCode().value()).isEqualTo(400);
            assertThat(problem.getBody().getProperties()).containsEntry("context", Map.of("reachedGrade", "NONE"));
        });
        assertThatThrownBy(() -> loadout.wearTitle(gold, Set.of(TitleTier.BRONZE, TitleTier.FER))).isInstanceOfSatisfying(Problem.class, problem ->
                assertThat(problem.getBody().getProperties()).containsEntry("context", Map.of("reachedGrade", "BRONZE")));
        assertThat(loadout.title()).isEmpty();
        loadout.wearTitle(new WornTitle(topic, TitleTier.BRONZE), Set.of(TitleTier.FER, TitleTier.BRONZE));
        assertThat(loadout.title()).contains(new WornTitle(topic, TitleTier.BRONZE));
        assertThat(events()).hasExactlyElementsOfTypes(PlayerTitleWorn.class);
    }

    @Test
    void wearingTheSameChangesNothing() {
        loadout.takeOffAvatar().takeOffTitle();
        assertThat(events()).isEmpty();

        loadout.wearAvatar(MICAH, false, OWNED).wearTitle(new WornTitle(topic, TitleTier.FER), Set.of(TitleTier.FER));
        assertThat(events()).hasExactlyElementsOfTypes(PlayerAvatarWorn.class, PlayerTitleWorn.class);
        forgetEvents();

        // Même si le droit a disparu : ni badge ni Premium, plus de palier.
        loadout.wearAvatar(MICAH, false, Set.of()).wearTitle(new WornTitle(topic, TitleTier.FER), Set.of());
        assertThat(events()).isEmpty();

        loadout.takeOffAvatar().takeOffTitle();
        assertThat(events()).hasExactlyElementsOfTypes(PlayerAvatarTakenOff.class, PlayerTitleTakenOff.class);
        forgetEvents();
        loadout.takeOffAvatar().takeOffTitle();
        assertThat(events()).isEmpty();
        assertThat(loadout.avatar()).isEmpty();
        assertThat(loadout.title()).isEmpty();
    }
}
