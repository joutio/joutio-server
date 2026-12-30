package com.joutio.topic.valueobject;

import com.joutio.topic.identifier.TopicIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Une image qu'un sujet affiche, ou l'une de ses questions. */
public record TopicImage(String url, TopicIdentifier topic, TopicImageRole role) implements ValueObject {}
