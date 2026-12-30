package com.joutio.player.event;

import com.joutio.player.identifier.BlockIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à un blocage. */
public sealed interface BlockEvent extends DomainEvent {

    BlockIdentifier block();

    PlayerIdentifier blocker();

    PlayerIdentifier blocked();

    record PlayerBlocked(BlockIdentifier block, PlayerIdentifier blocker, PlayerIdentifier blocked) implements BlockEvent {}

    record PlayerUnblocked(BlockIdentifier block, PlayerIdentifier blocker, PlayerIdentifier blocked) implements BlockEvent {}
}
