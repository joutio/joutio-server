package com.joutio.screen.view;

import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import org.jspecify.annotations.Nullable;

/** L'écran d'une recherche d'adversaire : {@code opponent} reste absent tant qu'elle cherche, {@code topic} aussi quand elle est au hasard. */
public record MatchmakingScreen(MatchmakingIdentifier matchmakingId, @Nullable TopicItem topic, @Nullable DuelPlayerCard opponent,
                                MatchmakingState state) {}
