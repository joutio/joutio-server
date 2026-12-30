package com.joutio.player.repository;

import com.joutio.player.aggregate.Follow;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.FollowIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface Follows extends Repository<Follow, FollowIdentifier>, JpaSpecificationExecutor<Follow> {

    Follow save(Follow follow);

    void delete(Follow follow);

    Optional<Follow> findByFollowerAndFollowed(Association<Player, PlayerIdentifier> follower, Association<Player, PlayerIdentifier> followed);

    List<Follow> findByFollower(Association<Player, PlayerIdentifier> follower);

    List<Follow> findByFollowed(Association<Player, PlayerIdentifier> followed);

    long countByFollower(Association<Player, PlayerIdentifier> follower);

    long countByFollowed(Association<Player, PlayerIdentifier> followed);

    @Modifying
    @Query("delete from Follow f where f.follower = :player or f.followed = :player")
    void deleteAllOf(Association<Player, PlayerIdentifier> player);
}
