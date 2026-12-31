package com.joutio.collection.repository;

import com.joutio.collection.aggregate.Loadout;
import com.joutio.collection.identifier.LoadoutIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface Loadouts extends Repository<Loadout, LoadoutIdentifier> {

    Loadout save(Loadout loadout);

    Optional<Loadout> findByPlayer(Association<Player, PlayerIdentifier> player);

    List<Loadout> findByPlayerIn(Collection<Association<Player, PlayerIdentifier>> players);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
