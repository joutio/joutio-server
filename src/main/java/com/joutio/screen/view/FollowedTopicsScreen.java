package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.valueobject.TopicCategory;
import java.util.List;

/** L'onglet Suivis : les univers des sujets publiés que le joueur suit, leur total, et une page de ces sujets. */
public record FollowedTopicsScreen(List<Universe> universes, long total, SearchResponse<TopicItem> topics) {

    public record Universe(TopicCategory category, long count) {}
}
