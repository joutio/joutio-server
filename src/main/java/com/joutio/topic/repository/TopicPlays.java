package com.joutio.topic.repository;

import com.joutio.topic.aggregate.TopicPlay;
import com.joutio.topic.identifier.TopicPlayIdentifier;
import java.time.Instant;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TopicPlays extends Repository<TopicPlay, TopicPlayIdentifier> {

    TopicPlay save(TopicPlay play);

    boolean existsById(TopicPlayIdentifier id);

    @Modifying
    @Query("delete from TopicPlay p where p.endedAt < :limit")
    void deleteOlderThan(Instant limit);
}
