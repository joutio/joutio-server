package com.joutio.screen.service;

import com.joutio.collection.aggregate.OwnedCosmetic;
import com.joutio.collection.service.OwnedCosmeticService;
import com.joutio.collection.valueobject.AvatarStyle;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.collection.valueobject.Unlock;
import com.joutio.collection.valueobject.Unlock.BadgeUnlock;
import com.joutio.collection.valueobject.Unlock.FreeUnlock;
import com.joutio.collection.valueobject.Unlock.PremiumUnlock;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.service.EarnedBadgeService;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeLevel;
import com.joutio.progression.valueobject.BadgeStanding;
import com.joutio.screen.view.AvatarTraitItem;
import com.joutio.screen.view.CollectionScreen;
import com.joutio.screen.view.CosmeticItem;
import com.joutio.screen.view.PlayerAvatar;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Le Coffre, relu aux signaux {@code COLLECTION} et {@code PROGRESSION}. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CollectionScreenService {

    private final OwnedCosmeticService ownedCosmetics;
    private final EarnedBadgeService badges;
    private final AccountService accounts;

    /** Ce qui se gagne ou se prête : ce qui est offert à tous n'y est pas. */
    public CollectionScreen of(PlayerIdentifier me) {
        return new CollectionScreen(cosmetics(me, cosmetic -> !cosmetic.free()));
    }

    /** Les cosmétiques retenus, dans l'ordre du catalogue. */
    public List<CosmeticItem> cosmetics(PlayerIdentifier me, Predicate<Cosmetic> kept) {
        Map<Cosmetic, OwnedCosmetic> owned = ownedCosmetics.of(me).stream().collect(Collectors.toMap(OwnedCosmetic::getCosmetic, Function.identity()));
        Map<Badge, BadgeStanding> standings = badges.standings(me).stream().collect(Collectors.toMap(BadgeStanding::badge, Function.identity()));
        boolean premium = accounts.premium(new AccountIdentifier(me.id()));
        return Arrays.stream(Cosmetic.values()).filter(kept).map(cosmetic -> new CosmeticItem(
                cosmetic,
                cosmetic.getType(),
                AvatarStyle.of(cosmetic).map(it -> PlayerAvatar.Style.valueOf(it.name())).orElse(null),
                AvatarTraitItem.of(cosmetic),
                Optional.ofNullable(owned.get(cosmetic)).map(OwnedCosmetic::getAcquiredAt).orElse(null),
                cosmetic.getUnlocks().stream().map(unlock -> unlock(unlock, standings)).toList(),
                cosmetic.usable(premium, owned.keySet()))).toList();
    }

    private static CosmeticItem.Unlock unlock(Unlock unlock, Map<Badge, BadgeStanding> standings) {
        return switch (unlock) {
            case FreeUnlock() -> new CosmeticItem.Unlock(CosmeticItem.UnlockType.FREE, null);
            case BadgeUnlock(BadgeLevel level) -> new CosmeticItem.Unlock(CosmeticItem.UnlockType.BADGE, condition(level, standings));
            case PremiumUnlock() -> new CosmeticItem.Unlock(CosmeticItem.UnlockType.PREMIUM, null);
        };
    }

    private static CosmeticItem.Condition condition(BadgeLevel level, Map<Badge, BadgeStanding> standings) {
        Badge badge = level.badge();
        int current = standings.get(badge).current();
        return new CosmeticItem.Condition(
                badge,
                badge.type(),
                badge.family(),
                level.tier(),
                badge.metric(),
                level.target(),
                Math.min(current, level.target()));
    }
}
