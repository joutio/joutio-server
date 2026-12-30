package com.joutio.progression.valueobject;

import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import org.jmolecules.ddd.types.ValueObject;

/** Un titre porté : un palier dans un sujet. Sans libellé, il suit le renommage du sujet. */
public record WornTitle(TopicIdentifier topic, TitleTier tier) implements ValueObject {}
