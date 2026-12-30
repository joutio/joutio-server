package com.joutio.screen.view;

import org.jspecify.annotations.Nullable;

/** Un joueur d'un salon, d'une recherche ou d'un duel. Le bot n'a ni Elo ni pays. */
public record DuelPlayerCard(PlayerCard player, @Nullable Integer rating, @Nullable String country) {}
