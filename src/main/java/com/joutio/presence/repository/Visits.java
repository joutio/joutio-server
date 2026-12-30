package com.joutio.presence.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.aggregate.Server;
import com.joutio.presence.aggregate.Visit;
import com.joutio.presence.identifier.ConnectionIdentifier;
import com.joutio.presence.identifier.ServerIdentifier;
import com.joutio.presence.identifier.VisitIdentifier;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface Visits extends Repository<Visit, VisitIdentifier> {

    Visit save(Visit visit);

    void delete(Visit visit);

    Optional<Visit> findByPlayer(Association<Player, PlayerIdentifier> player);

    List<Visit> findByPlayerInAndLastSeenAtIsNotNull(Collection<Association<Player, PlayerIdentifier>> players);

    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<Visit> findForChangeByPlayer(Association<Player, PlayerIdentifier> player);

    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    @Query("select v from Visit v join v.connections c where c.id = :connection")
    Optional<Visit> findForChangeByConnection(ConnectionIdentifier connection);

    @Query("select distinct v.player from Visit v join v.connections c where v.player in :players")
    List<Association<Player, PlayerIdentifier>> findOnline(Collection<Association<Player, PlayerIdentifier>> players);

    @Query("select count(v) from Visit v where v.connections is not empty")
    int countOnline();

    /** Ceux qui sont là, ou sont partis depuis cette heure. */
    @Query("select count(v) from Visit v where v.connections is not empty or v.leavesAt is not null or v.lastSeenAt > :since")
    int countSeenSince(Instant since);

    @Query("select c.id from Visit v join v.connections c where c.server = :server and c.closesAt <= :now")
    List<ConnectionIdentifier> findConnectionsToClose(Association<Server, ServerIdentifier> server, Instant now);

    /** Les connexions d'une instance qui n'existe plus. */
    @Query(value = "select c.id from connection c where not exists (select 1 from server s where s.id = c.server)", nativeQuery = true)
    List<UUID> findConnectionsWithoutServer();

    @Query("select v.player from Visit v where v.leavesAt <= :now")
    List<Association<Player, PlayerIdentifier>> findPlayersLeaving(Instant now);
}
