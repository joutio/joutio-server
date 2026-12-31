package com.joutio.chat.event;

import com.joutio.chat.identifier.ChatIdentifier;
import com.joutio.chat.identifier.ChatMessageIdentifier;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import java.util.List;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

/** Ce qui arrive à un fil ; {@code room} et {@code game} sont les écrans qui le montrent. */
public sealed interface ChatEvent extends DomainEvent {

    ChatIdentifier chat();

    @Nullable RoomIdentifier room();

    @Nullable GameIdentifier game();

    record MessageSent(ChatIdentifier chat, @Nullable RoomIdentifier room, @Nullable GameIdentifier game, ChatMessageIdentifier message, PlayerIdentifier author, PlayerIdentifier recipient, Instant sentAt) implements ChatEvent {}

    /** Ce joueur a vu tous les messages. */
    record ChatRead(ChatIdentifier chat, @Nullable RoomIdentifier room, @Nullable GameIdentifier game, PlayerIdentifier player) implements ChatEvent {}

    /** Son salon n'a mené à aucune partie. */
    record ChatDeleted(ChatIdentifier chat, @Nullable RoomIdentifier room, @Nullable GameIdentifier game, List<PlayerIdentifier> players) implements ChatEvent {}
}
