package com.joutio.topic.repository;

import com.joutio.topic.aggregate.StarterTopic;
import com.joutio.topic.identifier.StarterTopicIdentifier;
import java.util.Optional;
import org.jmolecules.ddd.types.Repository;

public interface StarterTopics extends Repository<StarterTopic, StarterTopicIdentifier> {

    StarterTopic save(StarterTopic starter);

    Optional<StarterTopic> findById(StarterTopicIdentifier id);

    boolean existsByChecksum(String checksum);
}
