package com.joutio.screen.view;

import com.joutio.progression.valueobject.LeaderboardScope;
import com.joutio.shared.valueobject.SearchResponse;
import java.time.YearMonth;
import org.jspecify.annotations.Nullable;

/**
 * Tous les classements d'un sujet.
 *
 * @param month   le mois montré, absent depuis toujours
 * @param country le pays déclaré du joueur
 * @param me      la ligne du joueur, même hors de la page, absente sans XP sur la période
 */
public record LeaderboardScreen(TopicItem topic, Period period, @Nullable YearMonth month, LeaderboardScope scope, @Nullable String country,
                                SearchResponse<LeaderboardRowItem> rows, @Nullable LeaderboardRowItem me) {

    public enum Period {ALL_TIME, MONTHLY}
}
