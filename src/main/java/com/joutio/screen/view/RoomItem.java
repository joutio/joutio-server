package com.joutio.screen.view;

import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Un salon qui attend ses joueurs ; personne n'a encore rejoint un salon partagé sans {@code opponent}. */
public record RoomItem(RoomIdentifier roomId, RoomOrigin origin, TopicItem topic, @Nullable PlayerCard opponent, Instant expiresAt) {}
