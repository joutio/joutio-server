package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;

/** Les joueurs que le joueur connecté bloque, les plus récents d’abord. */
public record BlockedPlayersScreen(SearchResponse<PlayerRowItem> players) {}
