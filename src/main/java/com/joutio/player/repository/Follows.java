package com.joutio.player.repository;

import com.joutio.player.aggregate.Follow;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.FollowIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface Follows extends Repository<Follow, FollowIdentifier> {

    Follow save(Follow follow);

    void delete(Follow follow);

    Optional<Follow> findByFollowerAndFollowed(Association<Player, PlayerIdentifier> follower, Association<Player, PlayerIdentifier> followed);

    List<Follow> findByFollower(Association<Player, PlayerIdentifier> follower);

    List<Follow> findByFollowed(Association<Player, PlayerIdentifier> followed);

    Page<Follow> findByFollower(Association<Player, PlayerIdentifier> follower, Pageable page);

    Page<Follow> findByFollowed(Association<Player, PlayerIdentifier> followed, Pageable page);

    /** Ceux qu'il suit et dont le pseudonyme contient ce texte, sans casse. */
    @Query("""
            select f from Follow f where f.follower = :follower and exists (
            select 1 from Player p where p.id.id = cast(f.followed as java.util.UUID) and locate(lower(:text), lower(p.pseudonym.pseudonym)) > 0)""")
    Page<Follow> followedNamed(Association<Player, PlayerIdentifier> follower, String text, Pageable page);

    /** Ceux qui le suivent et dont le pseudonyme contient ce texte, sans casse. */
    @Query("""
            select f from Follow f where f.followed = :followed and exists (
            select 1 from Player p where p.id.id = cast(f.follower as java.util.UUID) and locate(lower(:text), lower(p.pseudonym.pseudonym)) > 0)""")
    Page<Follow> followersNamed(Association<Player, PlayerIdentifier> followed, String text, Pageable page);

    long countByFollower(Association<Player, PlayerIdentifier> follower);

    long countByFollowed(Association<Player, PlayerIdentifier> followed);

    @Modifying
    @Query("delete from Follow f where f.follower = :player or f.followed = :player")
    void deleteAllOf(Association<Player, PlayerIdentifier> player);
}
