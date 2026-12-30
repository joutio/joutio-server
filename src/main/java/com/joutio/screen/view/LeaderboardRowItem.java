package com.joutio.screen.view;

/** Une ligne de classement : rang dans la portée, joueur et XP de la période. */
public record LeaderboardRowItem(int rank, PlayerCard player, int xp) {}
