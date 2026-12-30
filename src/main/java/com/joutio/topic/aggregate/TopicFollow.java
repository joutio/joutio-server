package com.joutio.topic.aggregate;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.event.TopicFollowEvent.TopicFollowed;
import com.joutio.topic.event.TopicFollowEvent.TopicUnfollowed;
import com.joutio.topic.identifier.TopicFollowIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Un joueur suit un sujet, pour le retrouver sur son accueil. */
@Getter
public class TopicFollow extends AbstractAggregateRoot<TopicFollow> implements AggregateRoot<TopicFollow, TopicFollowIdentifier> {

    private final TopicFollowIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private final Association<Topic, TopicIdentifier> topic;
    private final Instant since;

    public TopicFollow(PlayerIdentifier player, TopicIdentifier topic, Instant now) {
        this.id = new TopicFollowIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.topic = Association.forId(topic);
        this.since = now;
        registerEvent(new TopicFollowed(id, player, topic));
    }

    public TopicFollow end() {
        registerEvent(new TopicUnfollowed(id, player.getId(), topic.getId()));
        return this;
    }
}
