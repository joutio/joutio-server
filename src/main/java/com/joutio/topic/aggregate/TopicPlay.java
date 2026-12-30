package com.joutio.topic.aggregate;

import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.identifier.TopicPlayIdentifier;
import java.time.Instant;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Une partie jouée sur un sujet, sous l'identifiant de la partie : elle ne compte qu'une fois. Gardée deux jours, pour « En ce moment ». */
@Getter
public class TopicPlay extends AbstractAggregateRoot<TopicPlay> implements AggregateRoot<TopicPlay, TopicPlayIdentifier> {

    private final TopicPlayIdentifier id;
    private final Association<Topic, TopicIdentifier> topic;
    private final Instant endedAt;

    public TopicPlay(TopicPlayIdentifier id, TopicIdentifier topic, Instant endedAt) {
        this.id = id;
        this.topic = Association.forId(topic);
        this.endedAt = endedAt;
    }
}
