package com.joutio.screen.view;

import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import org.jspecify.annotations.Nullable;

/** Un sujet joué : ses duels, son XP et le palier atteint ; sans nom quand il n'existe plus. */
public record PlayedTopicItem(@Nullable TopicItem topic, TopicIdentifier topicId, int games, int xp, TitleTier tier) {}
