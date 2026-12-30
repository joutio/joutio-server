package com.joutio.progression.repository;

import java.util.List;
import java.util.Collection;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.identifier.LockerIdentifier;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface Lockers extends Repository<Locker, LockerIdentifier> {

    Locker save(Locker locker);

    Optional<Locker> findByPlayer(Association<Player, PlayerIdentifier> player);

    List<Locker> findByPlayerIn(Collection<Association<Player, PlayerIdentifier>> players);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
