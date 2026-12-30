package com.joutio.progression.entity;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.TopicProgress;
import com.joutio.progression.identifier.TopicMonthIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Entity;

/**
 * L'XP d'un joueur sur un sujet pendant un mois (UTC). Le sujet et le joueur sont ceux de sa progression, qui ne changent
 * jamais : le classement d'un mois se lit ainsi dans un seul index, sans parcourir les progressions.
 */
@Getter
public class TopicMonth implements Entity<TopicProgress, TopicMonthIdentifier> {

    private final TopicMonthIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private final Association<Topic, TopicIdentifier> topic;
    private final LocalDate month;
    private int xp;

    public TopicMonth(Association<Player, PlayerIdentifier> player, Association<Topic, TopicIdentifier> topic, LocalDate month) {
        this.id = new TopicMonthIdentifier(UUID.randomUUID());
        this.player = player;
        this.topic = topic;
        this.month = month;
    }

    public void gain(int gained) {
        xp += gained;
    }
}
