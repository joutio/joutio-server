package com.joutio.matchmaking.event;

import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.Availability;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

/** Ce qui arrive à une partie rapide. */
public sealed interface QuickMatchEvent extends DomainEvent {

    QuickMatchIdentifier quickMatch();

    PlayerIdentifier player();

    record QuickMatchOpened(QuickMatchIdentifier quickMatch, PlayerIdentifier player) implements QuickMatchEvent {}

    record QuickMatchTopicChanged(QuickMatchIdentifier quickMatch, PlayerIdentifier player) implements QuickMatchEvent {}

    record QuickMatchAvailabilityChanged(QuickMatchIdentifier quickMatch, PlayerIdentifier player, Availability availability) implements QuickMatchEvent {}

    /** Son joueur est absent et {@code caller} attend un adversaire, sur {@code topic} ou au hasard. */
    record QuickMatchCalled(QuickMatchIdentifier quickMatch, PlayerIdentifier player, PlayerIdentifier caller, @Nullable TopicIdentifier topic,
                            Instant calledAt, Instant answerBefore) implements QuickMatchEvent {}

    record QuickMatchJoined(QuickMatchIdentifier quickMatch, PlayerIdentifier player, RoomIdentifier room) implements QuickMatchEvent {}

    record QuickMatchClosed(QuickMatchIdentifier quickMatch, PlayerIdentifier player) implements QuickMatchEvent {}
}
