package com.joutio.collection.service;

import com.joutio.collection.aggregate.OwnedCosmetic;
import com.joutio.collection.repository.OwnedCosmetics;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.EarnedBadgeEvent.BadgeEarned;
import com.joutio.shared.exception.ConcurrentChange;
import java.time.Instant;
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

    @Transactional(readOnly = true)
    public List<OwnedCosmetic> of(PlayerIdentifier player) {
        return ownedCosmetics.findByPlayer(Association.forId(player));
    }

    @Transactional(readOnly = true)
    public Set<Cosmetic> cosmetics(PlayerIdentifier player) {
        return of(player).stream().map(OwnedCosmetic::getCosmetic).collect(Collectors.toSet());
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
