package com.joutio.progression.aggregate;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.EarnedBadgeEvent.BadgeEarned;
import com.joutio.progression.identifier.EarnedBadgeIdentifier;
import com.joutio.progression.valueobject.BadgeRung;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Un palier de badge acquis par un joueur, et quand. Acquis une fois, il le reste. */
@Getter
public class EarnedBadge extends AbstractAggregateRoot<EarnedBadge> implements AggregateRoot<EarnedBadge, EarnedBadgeIdentifier> {

    private final EarnedBadgeIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private final BadgeRung rung;
    private final Instant earnedAt;

    public EarnedBadge(PlayerIdentifier player, BadgeRung rung, Instant now) {
        this.id = new EarnedBadgeIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.rung = rung;
        this.earnedAt = now;
        registerEvent(new BadgeEarned(id, player, rung));
    }
}
