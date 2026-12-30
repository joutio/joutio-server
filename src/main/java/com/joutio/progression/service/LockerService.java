package com.joutio.progression.service;

import com.joutio.player.aggregate.Player;
import java.util.stream.Collectors;
import java.util.function.Function;
import java.util.Map;
import java.util.Collection;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.aggregate.TopicProgress;
import com.joutio.progression.repository.Lockers;
import com.joutio.progression.valueobject.Avatar;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.topic.valueobject.TitleTier;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class LockerService {

    private final Lockers lockers;
    private final PlayerProgressService progress;
    private final TopicProgressService topics;
    private final AccountService accounts;

    public void wearAvatar(PlayerIdentifier player, Avatar avatar) {
        boolean premium = accounts.premium(new AccountIdentifier(player.id()));
        boolean micahUnlocked = progress.of(player).micahUnlocked();
        lockers.save(locker(player).wearAvatar(avatar, premium, micahUnlocked));
    }

    public void takeOffAvatar(PlayerIdentifier player) {
        change(player, Locker::takeOffAvatar);
    }

    public void wearTitle(PlayerIdentifier player, WornTitle title) {
        Set<TitleTier> reached = topics.of(player, title.topic()).map(TopicProgress::getTitles).orElseGet(java.util.Map::of).keySet();
        lockers.save(locker(player).wearTitle(title, reached));
    }

    public void takeOffTitle(PlayerIdentifier player) {
        change(player, Locker::takeOffTitle);
    }

    /** Vide tant que le joueur n'a rien changé. */
    @Transactional(readOnly = true)
    public Optional<Locker> find(PlayerIdentifier player) {
        return lockers.findByPlayer(Association.forId(player));
    }

    @Transactional(readOnly = true)
    public Map<PlayerIdentifier, Locker> byPlayer(Collection<PlayerIdentifier> players) {
        return lockers.findByPlayerIn(players.stream().map(Association::<Player, PlayerIdentifier>forId).toList()).stream()
                .collect(Collectors.toMap(locker -> locker.getPlayer().getId(), Function.identity()));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        lockers.deleteByPlayer(Association.forId(new PlayerIdentifier(event.account().id())));
    }

    private Locker locker(PlayerIdentifier player) {
        return find(player).orElseGet(() -> new Locker(player));
    }

    /** Retirer ne crée pas de casier. */
    private void change(PlayerIdentifier player, UnaryOperator<Locker> change) {
        find(player).ifPresent(locker -> lockers.save(change.apply(locker)));
    }
}
