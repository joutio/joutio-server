package com.joutio.screen.view;

import com.joutio.topic.identifier.TopicIdentifier;

/** Le titre porté, sans son sujet composé. */
public record EquippedTitle(TopicIdentifier topicId, String tier) {}
