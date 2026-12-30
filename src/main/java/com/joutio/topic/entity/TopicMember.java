package com.joutio.topic.entity;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicMemberIdentifier;
import com.joutio.topic.valueobject.TeamRole;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Entity;

/** Un joueur dans l'équipe d'un sujet. */
@Getter
public class TopicMember implements Entity<Topic, TopicMemberIdentifier> {

    private final TopicMemberIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private @Enumerated(EnumType.STRING) TeamRole role;
    private final Instant addedAt;

    public TopicMember(PlayerIdentifier player, TeamRole role, Instant now) {
        this.id = new TopicMemberIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.role = role;
        this.addedAt = now;
    }

    public TopicMember become(TeamRole next) {
        role = next;
        return this;
    }
}
