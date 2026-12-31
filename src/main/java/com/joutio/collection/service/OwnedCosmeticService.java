package com.joutio.collection.service;

import com.joutio.collection.aggregate.OwnedCosmetic;
import com.joutio.collection.repository.OwnedCosmetics;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.collection.valueobject.CosmeticType;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.EarnedBadgeEvent.BadgeEarned;
import com.joutio.shared.exception.ConcurrentChange;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class OwnedCosmeticService {

    private final OwnedCosmetics ownedCosmetics;
    private final AccountService accounts;

    @Transactional(readOnly = true)
    public List<OwnedCosmetic> of(PlayerIdentifier player) {
        return ownedCosmetics.findByPlayer(Association.forId(player));
    }

    @Transactional(readOnly = true)
    public Set<Cosmetic> cosmetics(PlayerIdentifier player) {
        return of(player).stream().map(OwnedCosmetic::getCosmetic).collect(Collectors.toSet());
    }

    /** Ceux de ce type qu'il peut utiliser, dans l'ordre du catalogue : offerts à tous, possédés ou prêtés par Premium. */
    @Transactional(readOnly = true)
    public List<Cosmetic> usable(PlayerIdentifier player, CosmeticType type) {
        boolean premium = accounts.premium(new AccountIdentifier(player.id()));
        Set<Cosmetic> owned = cosmetics(player);
        return Arrays.stream(Cosmetic.values()).filter(it -> it.getType() == type && it.usable(premium, owned)).toList();
    }

    /** Reçu deux fois, un badge ne donne son cosmétique qu'une fois. */
    @ApplicationModuleListener
    void on(BadgeEarned event) {
        Cosmetic.givenBy(event.level()).forEach(cosmetic -> acquire(event.player(), cosmetic, event.earnedAt()));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        ownedCosmetics.deleteByPlayer(Association.forId(new PlayerIdentifier(event.account().id())));
    }

    private void acquire(PlayerIdentifier player, Cosmetic cosmetic, Instant acquiredAt) {
        if (ownedCosmetics.findByPlayerAndCosmetic(Association.forId(player), cosmetic).isEmpty()) {
            ownedCosmetics.save(new OwnedCosmetic(player, cosmetic, acquiredAt));
        }
    }
}
