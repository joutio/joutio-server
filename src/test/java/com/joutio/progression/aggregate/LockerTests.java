package com.joutio.progression.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.LockerEvent.PlayerAvatarTakenOff;
import com.joutio.progression.event.LockerEvent.PlayerAvatarWorn;
import com.joutio.progression.event.LockerEvent.PlayerTitleTakenOff;
import com.joutio.progression.event.LockerEvent.PlayerTitleWorn;
import com.joutio.progression.valueobject.Article;
import com.joutio.progression.valueobject.Avatar;
import com.joutio.progression.valueobject.AvatarStyle;
import com.joutio.progression.valueobject.AvatarStyleState;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.shared.exception.Problem;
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

class LockerTests {

    static final Avatar BASE = new Avatar(AvatarStyle.BASE, Map.of());
    static final Avatar MICAH = new Avatar(AvatarStyle.MICAH, Map.of("hair", "full", "hairColor", "#e6a57e"));
    static final Avatar LORELEI = new Avatar(AvatarStyle.LORELEI, Map.of());
    static final Avatar NOTIONISTS = new Avatar(AvatarStyle.NOTIONISTS, Map.of());

    static final Set<Article> OWNED = Set.of(Article.MICAH_AVATAR);

    final Locker locker = new Locker(new PlayerIdentifier(UUID.randomUUID()));
    final TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());

    Collection<Object> events() {
        Collection<Object> events = ReflectionTestUtils.invokeMethod(locker, "domainEvents");
        return events;
    }

    void forgetEvents() {
        ReflectionTestUtils.invokeMethod(locker, "clearDomainEvents");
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
        assertThat(AvatarStyle.BASE.state(false, Set.of())).isEqualTo(AvatarStyleState.AVAILABLE);
        assertThat(AvatarStyle.MICAH.state(false, Set.of())).isEqualTo(AvatarStyleState.REWARD_LOCKED);
        assertThat(AvatarStyle.MICAH.state(false, OWNED)).isEqualTo(AvatarStyleState.AVAILABLE);
        assertThat(AvatarStyle.MICAH.state(true, Set.of())).isEqualTo(AvatarStyleState.AVAILABLE);
        assertThat(AvatarStyle.LORELEI.state(false, OWNED)).isEqualTo(AvatarStyleState.PREMIUM_LOCKED);
        assertThat(AvatarStyle.NOTIONISTS.state(false, OWNED)).isEqualTo(AvatarStyleState.PREMIUM_LOCKED);

        locker.wearAvatar(BASE, false, Set.of());
        refused(() -> locker.wearAvatar(MICAH, false, Set.of()), "authorization:articleLocked", 403);
        refused(() -> locker.wearAvatar(LORELEI, false, OWNED), "authorization:premiumRequired", 403);
        refused(() -> locker.wearAvatar(NOTIONISTS, false, OWNED), "authorization:premiumRequired", 403);
        locker.wearAvatar(MICAH, false, OWNED);
        locker.wearAvatar(LORELEI, true, Set.of());
        locker.wearAvatar(NOTIONISTS, true, Set.of());
        assertThat(locker.avatar()).contains(NOTIONISTS);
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
        assertThatThrownBy(() -> locker.wearTitle(gold, Set.of())).isInstanceOfSatisfying(Problem.class, problem -> {
            assertThat(problem.getBody().getType().toString()).isEqualTo("urn:joutio:profile:titleNotEarned");
            assertThat(problem.getStatusCode().value()).isEqualTo(400);
            assertThat(problem.getBody().getProperties()).containsEntry("context", Map.of("reachedGrade", "NONE"));
        });
        assertThatThrownBy(() -> locker.wearTitle(gold, Set.of(TitleTier.BRONZE, TitleTier.FER))).isInstanceOfSatisfying(Problem.class, problem ->
                assertThat(problem.getBody().getProperties()).containsEntry("context", Map.of("reachedGrade", "BRONZE")));
        assertThat(locker.title()).isEmpty();
        locker.wearTitle(new WornTitle(topic, TitleTier.BRONZE), Set.of(TitleTier.FER, TitleTier.BRONZE));
        assertThat(locker.title()).contains(new WornTitle(topic, TitleTier.BRONZE));
        assertThat(events()).hasExactlyElementsOfTypes(PlayerTitleWorn.class);
    }

    @Test
    void wearingTheSameChangesNothing() {
        locker.takeOffAvatar().takeOffTitle();
        assertThat(events()).isEmpty();

        locker.wearAvatar(MICAH, false, OWNED).wearTitle(new WornTitle(topic, TitleTier.FER), Set.of(TitleTier.FER));
        assertThat(events()).hasExactlyElementsOfTypes(PlayerAvatarWorn.class, PlayerTitleWorn.class);
        forgetEvents();

        // Même si le droit a disparu : ni badge ni Premium, plus de palier.
        locker.wearAvatar(MICAH, false, Set.of()).wearTitle(new WornTitle(topic, TitleTier.FER), Set.of());
        assertThat(events()).isEmpty();

        locker.takeOffAvatar().takeOffTitle();
        assertThat(events()).hasExactlyElementsOfTypes(PlayerAvatarTakenOff.class, PlayerTitleTakenOff.class);
        forgetEvents();
        locker.takeOffAvatar().takeOffTitle();
        assertThat(events()).isEmpty();
        assertThat(locker.avatar()).isEmpty();
        assertThat(locker.title()).isEmpty();
    }
}
