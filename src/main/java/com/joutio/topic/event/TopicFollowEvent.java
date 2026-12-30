package com.joutio.topic.event;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicFollowIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive au suivi d'un sujet. */
public sealed interface TopicFollowEvent extends DomainEvent {

    TopicFollowIdentifier follow();

    PlayerIdentifier player();

    TopicIdentifier topic();

    record TopicFollowed(TopicFollowIdentifier follow, PlayerIdentifier player, TopicIdentifier topic) implements TopicFollowEvent {}

    record TopicUnfollowed(TopicFollowIdentifier follow, PlayerIdentifier player, TopicIdentifier topic) implements TopicFollowEvent {}
}
