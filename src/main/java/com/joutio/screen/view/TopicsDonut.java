package com.joutio.screen.view;

import com.joutio.topic.identifier.TopicIdentifier;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Le donut des sujets les plus joués ; {@code otherGames} réunit les duels de tous les autres. */
public record TopicsDonut(List<Segment> segments, int otherGames) {

    public record Segment(@Nullable TopicItem topic, TopicIdentifier topicId, int games) {}
}
