package com.joutio.screen.view;

import org.jspecify.annotations.Nullable;

/** Un joueur tel qu'on le choisit : {@code wins} et {@code duels} contre des joueurs ; {@code ratingToWin}, l'Elo que le battre rapporterait au lecteur. */
public record SeekerCard(DuelPlayerCard player, @Nullable EquippedTitleItem title, int wins, int duels, int ratingToWin) {}
