package com.joutio.player.repository;

import com.joutio.player.aggregate.Block;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.BlockIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface Blocks extends Repository<Block, BlockIdentifier> {

    Block save(Block block);

    void delete(Block block);

    Optional<Block> findByBlockerAndBlocked(Association<Player, PlayerIdentifier> blocker, Association<Player, PlayerIdentifier> blocked);

    List<Block> findByBlockerOrderBySinceDesc(Association<Player, PlayerIdentifier> blocker);

    Page<Block> findByBlocker(Association<Player, PlayerIdentifier> blocker, Pageable page);

    @Query("select count(b) > 0 from Block b where (b.blocker = :one and b.blocked = :other) or (b.blocker = :other and b.blocked = :one)")
    boolean between(Association<Player, PlayerIdentifier> one, Association<Player, PlayerIdentifier> other);

    @Modifying
    @Query("delete from Block b where b.blocker = :player or b.blocked = :player")
    void deleteAllOf(Association<Player, PlayerIdentifier> player);
}
