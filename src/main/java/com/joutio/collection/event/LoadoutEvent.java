package com.joutio.collection.event;

import com.joutio.collection.identifier.LoadoutIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à ce que porte un joueur. */
public sealed interface LoadoutEvent extends DomainEvent {

    LoadoutIdentifier loadout();

    PlayerIdentifier player();

    record PlayerAvatarWorn(LoadoutIdentifier loadout, PlayerIdentifier player) implements LoadoutEvent {}

    record PlayerAvatarTakenOff(LoadoutIdentifier loadout, PlayerIdentifier player) implements LoadoutEvent {}

    record PlayerTitleWorn(LoadoutIdentifier loadout, PlayerIdentifier player) implements LoadoutEvent {}

    record PlayerTitleTakenOff(LoadoutIdentifier loadout, PlayerIdentifier player) implements LoadoutEvent {}
}
