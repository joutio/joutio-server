package com.joutio.topic.event;

import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.identifier.TopicPlayIdentifier;
import com.joutio.topic.valueobject.AnsweredQuestion;
import java.time.Instant;
import java.util.List;
import org.jmolecules.event.types.DomainEvent;

/** Une partie s'est terminée sur un sujet. Le module qui fait jouer l'implémente. */
public interface TopicPlayed extends DomainEvent {

    TopicPlayIdentifier play();

    TopicIdentifier topic();

    Instant endedAt();

    List<AnsweredQuestion> answers();
}
