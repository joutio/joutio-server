package com.joutio.collection.aggregate;

import com.joutio.collection.event.OwnedCosmeticEvent.CosmeticAcquired;
import com.joutio.collection.identifier.OwnedCosmeticIdentifier;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Un cosmétique possédé par un joueur, définitivement. */
@Getter
public class OwnedCosmetic extends AbstractAggregateRoot<OwnedCosmetic> implements AggregateRoot<OwnedCosmetic, OwnedCosmeticIdentifier> {

    private final OwnedCosmeticIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private final @Enumerated(EnumType.STRING) Cosmetic cosmetic;
    private final Instant acquiredAt;
    private @Version Long version;

    public OwnedCosmetic(PlayerIdentifier player, Cosmetic cosmetic, Instant acquiredAt) {
        this.id = new OwnedCosmeticIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.cosmetic = cosmetic;
        this.acquiredAt = acquiredAt;
        registerEvent(new CosmeticAcquired(id, player, cosmetic));
    }
}
