package com.joutio.topic.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.aggregate.TopicFollow;
import com.joutio.topic.identifier.TopicFollowIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TopicFollows extends Repository<TopicFollow, TopicFollowIdentifier> {

    TopicFollow save(TopicFollow follow);

    void delete(TopicFollow follow);

    long countByTopic(Association<Topic, TopicIdentifier> topic);

    Optional<TopicFollow> findByPlayerAndTopic(Association<Player, PlayerIdentifier> player, Association<Topic, TopicIdentifier> topic);

    @Modifying
    @Query("delete from TopicFollow f where f.player = :player")
    void deleteAllOf(Association<Player, PlayerIdentifier> player);

    @Modifying
    @Query("delete from TopicFollow f where f.topic = :topic")
    void deleteAllOn(Association<Topic, TopicIdentifier> topic);
}
