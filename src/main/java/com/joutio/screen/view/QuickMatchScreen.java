package com.joutio.screen.view;

import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import org.jspecify.annotations.Nullable;

/** Sa propre partie rapide. {@code opponent} et {@code roomId} arrivent ensemble, quand un autre joueur la rejoint ; {@code topic} est absent tant qu'elle est au hasard. */
public record QuickMatchScreen(QuickMatchIdentifier quickMatchId, @Nullable TopicItem topic, @Nullable DuelPlayerCard opponent, @Nullable RoomIdentifier roomId) {}
