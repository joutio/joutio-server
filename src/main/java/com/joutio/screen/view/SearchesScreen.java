package com.joutio.screen.view;

import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Les joueurs que le lecteur peut choisir : ceux qui cherchent un adversaire, et ceux qui ont ouvert une partie rapide. Chaque liste va du plus proche en Elo au plus éloigné. */
public record SearchesScreen(List<SearchItem> searches, List<QuickMatchItem> quickMatches) {

    /** Une recherche, de {@code startedAt} à {@code deadlineAt}. {@code topic} est absent quand elle est au hasard. */
    public record SearchItem(MatchmakingIdentifier matchmakingId, SeekerCard seeker, @Nullable TopicItem topic, Instant startedAt, Instant deadlineAt) {}

    /** Une partie rapide, sans échéance. {@code topic} est absent quand elle est au hasard. */
    public record QuickMatchItem(QuickMatchIdentifier quickMatchId, SeekerCard seeker, @Nullable TopicItem topic) {}
}
