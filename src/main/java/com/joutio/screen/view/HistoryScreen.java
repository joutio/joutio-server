package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import org.jspecify.annotations.Nullable;

/** Les parties filtrées, et ce que les filtres désignent. Le sujet est nommé tel qu'il a été joué. */
public record HistoryScreen(SearchResponse<MatchItem> matches, @Nullable PlayerCard opponent, @Nullable TopicItem topic) {}
