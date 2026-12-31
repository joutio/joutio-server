package com.joutio.progression.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.PlayerRating;
import com.joutio.progression.identifier.PlayerRatingIdentifier;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;

public interface PlayerRatings extends Repository<PlayerRating, PlayerRatingIdentifier> {

    PlayerRating save(PlayerRating rating);

    Optional<PlayerRating> findByPlayer(Association<Player, PlayerIdentifier> player);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
