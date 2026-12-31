package com.joutio.collection.repository;

import com.joutio.collection.aggregate.OwnedCosmetic;
import com.joutio.collection.identifier.OwnedCosmeticIdentifier;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface OwnedCosmetics extends Repository<OwnedCosmetic, OwnedCosmeticIdentifier> {

    OwnedCosmetic save(OwnedCosmetic ownedCosmetic);

    List<OwnedCosmetic> findByPlayer(Association<Player, PlayerIdentifier> player);

    Optional<OwnedCosmetic> findByPlayerAndCosmetic(Association<Player, PlayerIdentifier> player, Cosmetic cosmetic);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
