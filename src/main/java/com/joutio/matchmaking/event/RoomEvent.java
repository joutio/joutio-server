package com.joutio.matchmaking.event;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.RoomFailureReason;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.RoomPlayed;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.List;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à un salon ; {@code players} sont ses joueurs humains. */
public sealed interface RoomEvent extends DomainEvent {

    RoomIdentifier room();

    List<PlayerIdentifier> players();

    record RoomCreated(RoomIdentifier room, List<PlayerIdentifier> players) implements RoomEvent {}

    record RoomEntered(RoomIdentifier room, List<PlayerIdentifier> players, PlayerIdentifier player) implements RoomEvent {}

    record RoomLeft(RoomIdentifier room, List<PlayerIdentifier> players, PlayerIdentifier player) implements RoomEvent {}

    /** Les deux joueurs sont là : leur partie a son heure. L'un sort ou annule avant : elle ne part pas. */
    record RoomScheduled(RoomIdentifier room, List<PlayerIdentifier> players, Instant startsAt) implements RoomEvent {}

    /** Le joueur présent appelle l'absent. */
    record RoomReminded(RoomIdentifier room, List<PlayerIdentifier> players, PlayerIdentifier caller, PlayerIdentifier called, TopicIdentifier topic, Instant expiresAt, Instant calledAt) implements RoomEvent {}

    /** L'heure est venue : leur partie est créée. */
    record RoomCompleted(RoomIdentifier room, List<PlayerIdentifier> players, GameIdentifier game, PlayerIdentifier initiator, boolean challenge) implements RoomEvent, RoomPlayed {}

    record RoomFailed(RoomIdentifier room, List<PlayerIdentifier> players, RoomFailureReason reason) implements RoomEvent {}

    record RoomCancelled(RoomIdentifier room, List<PlayerIdentifier> players) implements RoomEvent {}

    record RoomExpired(RoomIdentifier room, List<PlayerIdentifier> players) implements RoomEvent {}
}
