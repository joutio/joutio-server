package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import java.util.List;

/** L'écran Sujets du staff : comme {@link TopicsScreen}, brouillons compris. */
public record StaffTopicsScreen(List<TopicsScreen.Universe> universes, SearchResponse<StaffTopicItem> topics) {}
