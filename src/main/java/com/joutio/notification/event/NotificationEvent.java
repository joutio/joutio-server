package com.joutio.notification.event;

import com.joutio.notification.identifier.NotificationIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à une notification. */
public sealed interface NotificationEvent extends DomainEvent {

    NotificationIdentifier notification();

    PlayerIdentifier recipient();

    record NotificationCreated(NotificationIdentifier notification, PlayerIdentifier recipient) implements NotificationEvent {}

    record NotificationRead(NotificationIdentifier notification, PlayerIdentifier recipient) implements NotificationEvent {}

    /** Le salon du défi accepté n'attend plus personne. */
    record NotificationRoomClosed(NotificationIdentifier notification, PlayerIdentifier recipient) implements NotificationEvent {}

    record NotificationDeleted(NotificationIdentifier notification, PlayerIdentifier recipient) implements NotificationEvent {}
}
