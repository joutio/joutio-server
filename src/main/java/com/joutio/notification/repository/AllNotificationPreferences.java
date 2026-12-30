package com.joutio.notification.repository;

import com.joutio.notification.aggregate.NotificationPreferences;
import com.joutio.notification.identifier.NotificationPreferencesIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface AllNotificationPreferences extends Repository<NotificationPreferences, NotificationPreferencesIdentifier> {

    NotificationPreferences save(NotificationPreferences preferences);

    void delete(NotificationPreferences preferences);

    Optional<NotificationPreferences> findByPlayer(Association<Player, PlayerIdentifier> player);
}
