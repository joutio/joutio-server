package com.joutio.screen.view;

import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Les joueurs qui cherchent un adversaire et que le lecteur peut choisir, du plus proche en Elo au plus éloigné ; et les sujets à lancer quand personne ne cherche. */
public record SearchesScreen(List<SearchItem> searches, List<TopicItem> topics) {

    /**
     * Une recherche. {@code topic} est absent quand elle est au hasard. {@code ratingToWin} : ce qu'une victoire rapporterait au lecteur. Elle dure
     * de {@code startedAt} à {@code deadlineAt}.
     */
    public record SearchItem(MatchmakingIdentifier matchmakingId, DuelPlayerCard player, @Nullable EquippedTitleItem title, @Nullable TopicItem topic,
                             int wins, int duels, int ratingToWin, Instant startedAt, Instant deadlineAt) {}
}
