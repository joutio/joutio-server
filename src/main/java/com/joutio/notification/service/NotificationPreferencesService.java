package com.joutio.notification.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.notification.aggregate.NotificationPreferences;
import com.joutio.notification.repository.AllNotificationPreferences;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.Set;
import org.jmolecules.ddd.types.Association;
import org.springframework.modulith.events.ApplicationModuleListener;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

/** Les catégories que chaque joueur reçoit. */
@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class NotificationPreferencesService {

    private final AllNotificationPreferences all;

    public void disable(PlayerIdentifier me, NotificationCategory category) {
        NotificationPreferences preferences = all.findByPlayer(Association.forId(me)).orElseGet(() -> new NotificationPreferences(me));
        all.save(preferences.disable(category));
    }

    public void enable(PlayerIdentifier me, NotificationCategory category) {
        all.findByPlayer(Association.forId(me)).ifPresent(it -> all.save(it.enable(category)));
    }

    @Transactional(readOnly = true)
    public boolean enabled(PlayerIdentifier player, NotificationCategory category) {
        return all.findByPlayer(Association.forId(player)).map(it -> it.enabled(category)).orElse(true);
    }

    /** Les catégories qu'il a coupées. */
    @Transactional(readOnly = true)
    public Set<NotificationCategory> disabled(PlayerIdentifier player) {
        return all.findByPlayer(Association.forId(player)).map(it -> Set.copyOf(it.getDisabled())).orElse(Set.of());
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        all.findByPlayer(Association.forId(new PlayerIdentifier(event.account().id()))).ifPresent(all::delete);
    }
}
