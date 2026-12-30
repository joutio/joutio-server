package com.joutio.notification.event;

import com.joutio.notification.identifier.NotificationPreferencesIdentifier;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive aux préférences de notification d'un joueur. */
public sealed interface NotificationPreferencesEvent extends DomainEvent {

    NotificationPreferencesIdentifier preferences();

    PlayerIdentifier player();

    record NotificationCategoryEnabled(NotificationPreferencesIdentifier preferences, PlayerIdentifier player, NotificationCategory category)
            implements NotificationPreferencesEvent {}

    record NotificationCategoryDisabled(NotificationPreferencesIdentifier preferences, PlayerIdentifier player, NotificationCategory category)
            implements NotificationPreferencesEvent {}
}
