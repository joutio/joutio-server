package com.joutio.progression.valueobject;

import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import java.time.Instant;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.ValueObject;

/** Un palier atteint dans un sujet, et quand. */
public record UnlockedTitle(Association<Topic, TopicIdentifier> topic, TitleTier tier, Instant unlockedAt) implements ValueObject {}
