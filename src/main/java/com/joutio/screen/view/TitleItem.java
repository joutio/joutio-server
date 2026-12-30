package com.joutio.screen.view;

import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Un titre débloqué ; sans sujet quand il n'existe plus. {@code title} est le titre saisi par le sujet dans la langue du lecteur,
 * à défaut en français ; sans titre saisi, le client compose « palier · sujet ».
 */
public record TitleItem(@Nullable TopicItem topic, TopicIdentifier topicId, TitleTier tier, @Nullable String title, Instant unlockedAt) {}
