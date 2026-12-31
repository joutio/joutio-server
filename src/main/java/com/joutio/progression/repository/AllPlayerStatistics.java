package com.joutio.progression.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.PlayerStatistics;
import com.joutio.progression.identifier.PlayerStatisticsIdentifier;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface AllPlayerStatistics extends Repository<PlayerStatistics, PlayerStatisticsIdentifier> {

    PlayerStatistics save(PlayerStatistics statistics);

    Optional<PlayerStatistics> findByPlayer(Association<Player, PlayerIdentifier> player);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
