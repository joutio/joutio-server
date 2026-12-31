package com.joutio.collection.service;

import com.joutio.collection.aggregate.Loadout;
import com.joutio.collection.repository.Loadouts;
import com.joutio.collection.valueobject.Avatar;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.collection.valueobject.WornTitle;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountPremiumExpired;
import com.joutio.identity.event.AccountEvent.AccountPremiumRevoked;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.TopicMastery;
import com.joutio.progression.service.TopicMasteryService;
import com.joutio.shared.exception.ConcurrentChange;
import com.joutio.topic.valueobject.TitleTier;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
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
public class LoadoutService {

    private final Loadouts loadouts;
    private final OwnedCosmeticService ownedCosmetics;
    private final TopicMasteryService topics;
    private final AccountService accounts;

    public void wearAvatar(PlayerIdentifier player, Avatar avatar) {
        boolean premium = accounts.premium(new AccountIdentifier(player.id()));
        loadouts.save(loadout(player).wearAvatar(avatar, premium, ownedCosmetics.cosmetics(player)));
    }

    public void takeOffAvatar(PlayerIdentifier player) {
        change(player, Loadout::takeOffAvatar);
    }

    public void wearTitle(PlayerIdentifier player, WornTitle title) {
        Set<TitleTier> reached = topics.of(player, title.topic()).map(TopicMastery::getTitles).orElseGet(java.util.Map::of).keySet();
        loadouts.save(loadout(player).wearTitle(title, reached));
    }

    public void takeOffTitle(PlayerIdentifier player) {
        change(player, Loadout::takeOffTitle);
    }

    /** Vide tant que le joueur n'a rien changé. */
    @Transactional(readOnly = true)
    public Optional<Loadout> find(PlayerIdentifier player) {
        return loadouts.findByPlayer(Association.forId(player));
    }

    @Transactional(readOnly = true)
    public Map<PlayerIdentifier, Loadout> byPlayer(Collection<PlayerIdentifier> players) {
        return loadouts.findByPlayerIn(players.stream().map(Association::<Player, PlayerIdentifier>forId).toList()).stream()
                .collect(Collectors.toMap(loadout -> loadout.getPlayer().getId(), Function.identity()));
    }

    @ApplicationModuleListener
    void on(AccountPremiumRevoked event) {
        returnLentAvatar(new PlayerIdentifier(event.account().id()));
    }

    @ApplicationModuleListener
    void on(AccountPremiumExpired event) {
        returnLentAvatar(new PlayerIdentifier(event.account().id()));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        loadouts.deleteByPlayer(Association.forId(new PlayerIdentifier(event.account().id())));
    }

    /** Le droit est relu : Premium repris entre-temps, l'avatar reste. */
    private void returnLentAvatar(PlayerIdentifier player) {
        boolean premium = accounts.premium(new AccountIdentifier(player.id()));
        Set<Cosmetic> owned = ownedCosmetics.cosmetics(player);
        change(player, loadout -> loadout.returnLentAvatar(premium, owned));
    }

    private Loadout loadout(PlayerIdentifier player) {
        return find(player).orElseGet(() -> new Loadout(player));
    }

    /** Retirer ne crée pas d'équipement. */
    private void change(PlayerIdentifier player, UnaryOperator<Loadout> change) {
        find(player).ifPresent(loadout -> loadouts.save(change.apply(loadout)));
    }
}
