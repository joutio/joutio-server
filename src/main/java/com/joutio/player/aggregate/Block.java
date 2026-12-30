package com.joutio.player.aggregate;

import com.joutio.player.event.BlockEvent.PlayerBlocked;
import com.joutio.player.event.BlockEvent.PlayerUnblocked;
import com.joutio.player.identifier.BlockIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/** Un joueur en bloque un autre : ils ne peuvent plus se suivre ni se défier. */
@Getter
public class Block extends AbstractAggregateRoot<Block> implements AggregateRoot<Block, BlockIdentifier> {

    private final BlockIdentifier id;
    private final Association<Player, PlayerIdentifier> blocker;
    private final Association<Player, PlayerIdentifier> blocked;
    private final Instant since;

    public Block(PlayerIdentifier blocker, PlayerIdentifier blocked, Instant now) {
        if (blocker.equals(blocked)) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:player:blockSelf", "Un joueur ne peut pas se bloquer");
        }
        this.id = new BlockIdentifier(UUID.randomUUID());
        this.blocker = Association.forId(blocker);
        this.blocked = Association.forId(blocked);
        this.since = now;
        registerEvent(new PlayerBlocked(id, blocker, blocked));
    }

    /** Lève le blocage ; le service l'efface ensuite. */
    public Block lift() {
        registerEvent(new PlayerUnblocked(id, blocker.getId(), blocked.getId()));
        return this;
    }
}
