package com.joutio.screen.view;

import com.joutio.player.aggregate.Player;
import org.jspecify.annotations.Nullable;

/** Le profil public d'un joueur, tel que le staff le contrôle. */
public record AdminProfileItem(PlayerCard player, @Nullable String bio, @Nullable String country, @Nullable String bannerUrl) {

    public static AdminProfileItem of(Player player, PlayerCard card) {
        return new AdminProfileItem(card,
                player.getBio() == null ? null : player.getBio().bio(),
                player.getCountry() == null ? null : player.getCountry().country(),
                player.getBanner() == null ? null : player.getBanner().bannerUrl());
    }
}
