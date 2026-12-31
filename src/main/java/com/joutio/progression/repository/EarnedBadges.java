package com.joutio.progression.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.EarnedBadge;
import com.joutio.progression.identifier.EarnedBadgeIdentifier;
import java.util.List;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface EarnedBadges extends Repository<EarnedBadge, EarnedBadgeIdentifier> {

    EarnedBadge save(EarnedBadge badge);

    List<EarnedBadge> findByPlayer(Association<Player, PlayerIdentifier> player);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
