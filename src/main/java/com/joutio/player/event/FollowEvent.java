package com.joutio.player.event;

import com.joutio.player.identifier.FollowIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à un suivi. */
public sealed interface FollowEvent extends DomainEvent {

    FollowIdentifier follow();

    PlayerIdentifier follower();

    PlayerIdentifier followed();

    record PlayerFollowed(FollowIdentifier follow, PlayerIdentifier follower, PlayerIdentifier followed) implements FollowEvent {}

    record PlayerUnfollowed(FollowIdentifier follow, PlayerIdentifier follower, PlayerIdentifier followed) implements FollowEvent {}
}
