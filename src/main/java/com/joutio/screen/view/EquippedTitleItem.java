package com.joutio.screen.view;

import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import org.jspecify.annotations.Nullable;

/**
 * Le titre porté par un joueur : un palier dans un sujet, absent quand le sujet n'existe plus. {@code title} est le titre saisi par
 * le sujet dans la langue du lecteur, à défaut en français ; sans titre saisi, le client compose « palier · sujet ».
 */
public record EquippedTitleItem(@Nullable TopicItem topic, TopicIdentifier topicId, TitleTier tier, @Nullable String title) {}
