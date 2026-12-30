package com.joutio.screen.view;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Mon profil.
 *
 * @param player absent tant que le profil n'est pas écrit
 * @param rating Elo, absent avant le premier duel classé
 * @param games  duels entre humains, classés ou non
 */
public record ProfileScreen(@Nullable PlayerCard player, @Nullable String bannerUrl, @Nullable EquippedTitleItem equippedTitle,
                            @Nullable Integer rating, int peakRating, @Nullable String country, @Nullable String bio, int games,
                            int followers, int following, Statistics statistics, BadgeCollection badges, List<TitleItem> recentTitles,
                            List<MatchItem> recentGames) {

    public record Statistics(int currentStreak, int wins, int draws, int losses, TopicsDonut topics) {}
}
