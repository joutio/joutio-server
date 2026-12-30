package com.joutio.topic.aggregate;

import com.joutio.topic.identifier.StarterTopicIdentifier;
import jakarta.persistence.Version;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Un sujet de départ déjà installé, sous l'identifiant du sujet : supprimé ensuite par l'équipe, il ne revient pas. */
@Getter
public class StarterTopic extends AbstractAggregateRoot<StarterTopic> implements AggregateRoot<StarterTopic, StarterTopicIdentifier> {

    private final StarterTopicIdentifier id;
    /** L'empreinte du fichier installé. */
    private String checksum;
    private @Version Long version;

    public StarterTopic(StarterTopicIdentifier id, String checksum) {
        this.id = id;
        this.checksum = checksum;
    }

    public StarterTopic installed(String checksum) {
        this.checksum = checksum;
        return this;
    }
}
