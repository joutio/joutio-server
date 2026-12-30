package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;

/** Les deux compteurs, sans la recherche, et la page de l'onglet ouvert, les suivis les plus récents d'abord. */
public record SocialScreen(int following, int followers, SocialTab tab, SearchResponse<PlayerRowItem> players) {}
