package com.joutio.collection.event;

import com.joutio.collection.identifier.OwnedCosmeticIdentifier;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à ce que possède un joueur. */
public sealed interface OwnedCosmeticEvent extends DomainEvent {

    OwnedCosmeticIdentifier ownedCosmetic();

    PlayerIdentifier player();

    record CosmeticAcquired(OwnedCosmeticIdentifier ownedCosmetic, PlayerIdentifier player, Cosmetic cosmetic) implements OwnedCosmeticEvent {}
}
