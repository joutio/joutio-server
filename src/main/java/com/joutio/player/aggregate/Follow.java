package com.joutio.player.aggregate;

import com.joutio.player.event.FollowEvent.PlayerFollowed;
import com.joutio.player.event.FollowEvent.PlayerUnfollowed;
import com.joutio.player.identifier.FollowIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.problem.FollowProblem.FollowSelf;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Un joueur en suit un autre. Impossible entre deux joueurs dont l'un bloque l'autre. */
@Getter
public class Follow extends AbstractAggregateRoot<Follow> implements AggregateRoot<Follow, FollowIdentifier> {

    private final FollowIdentifier id;
    private final Association<Player, PlayerIdentifier> follower;
    private final Association<Player, PlayerIdentifier> followed;
    private final Instant since;

    public Follow(PlayerIdentifier follower, PlayerIdentifier followed, Instant now) {
        if (follower.equals(followed)) {
            throw new FollowSelf();
        }
        this.id = new FollowIdentifier(UUID.randomUUID());
        this.follower = Association.forId(follower);
        this.followed = Association.forId(followed);
        this.since = now;
        registerEvent(new PlayerFollowed(id, follower, followed));
    }

    /** L'autre joueur de ce suivi. */
    public PlayerIdentifier other(PlayerIdentifier player) {
        return follower.pointsTo(player) ? followed.getId() : follower.getId();
    }

    /** Annonce la fin du suivi ; le service l'efface ensuite. */
    public Follow end() {
        registerEvent(new PlayerUnfollowed(id, follower.getId(), followed.getId()));
        return this;
    }
}
