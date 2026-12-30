package com.joutio.screen.view;

import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import org.jspecify.annotations.Nullable;

/** L'écran d'une recherche d'adversaire : {@code opponent} reste absent tant qu'elle cherche. */
public record MatchmakingScreen(MatchmakingIdentifier matchmakingId, TopicItem topic, @Nullable DuelPlayerCard opponent,
                                MatchmakingState state) {}
