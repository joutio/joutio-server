package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.valueobject.TopicCategory;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** L'écran Sujets : chaque univers compté sans le choix d'univers, et la page des sujets. */
public record TopicsScreen(List<Universe> universes, SearchResponse<TopicItem> topics) {

    public record Universe(TopicCategory category, long count) {

        /** Les univers dans leur ordre, zéro compris. */
        public static List<Universe> of(Map<TopicCategory, Long> counts) {
            return Arrays.stream(TopicCategory.values()).map(category -> new Universe(category, counts.getOrDefault(category, 0L))).toList();
        }
    }
}
