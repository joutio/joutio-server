package com.joutio.progression.event;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.identifier.LockerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à ce que porte un joueur. */
public sealed interface LockerEvent extends DomainEvent {

    LockerIdentifier locker();

    PlayerIdentifier player();

    record PlayerAvatarWorn(LockerIdentifier locker, PlayerIdentifier player) implements LockerEvent {}

    record PlayerAvatarTakenOff(LockerIdentifier locker, PlayerIdentifier player) implements LockerEvent {}

    record PlayerTitleWorn(LockerIdentifier locker, PlayerIdentifier player) implements LockerEvent {}

    record PlayerTitleTakenOff(LockerIdentifier locker, PlayerIdentifier player) implements LockerEvent {}
}
