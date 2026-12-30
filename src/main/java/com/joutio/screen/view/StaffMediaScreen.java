package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;

/** Modération › Médias ; {@code truncated} quand le stockage n'a pas été lu jusqu'au bout. */
public record StaffMediaScreen(SearchResponse<StaffMediaItem> media, boolean truncated) {}
