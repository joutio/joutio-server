package com.joutio.progression.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.PlayerProgress;
import com.joutio.progression.identifier.PlayerProgressIdentifier;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface PlayerProgresses extends Repository<PlayerProgress, PlayerProgressIdentifier> {

    PlayerProgress save(PlayerProgress progress);

    Optional<PlayerProgress> findByPlayer(Association<Player, PlayerIdentifier> player);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
