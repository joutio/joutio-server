package com.joutio.presence.repository;

import com.joutio.presence.aggregate.Server;
import com.joutio.presence.identifier.ServerIdentifier;
import java.time.Instant;
import java.util.Optional;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface Servers extends Repository<Server, ServerIdentifier> {

    Server save(Server server);

    void delete(Server server);

    Optional<Server> findById(ServerIdentifier id);

    @Modifying
    @Query("delete from Server s where s.aliveAt < :limit")
    void deleteSilentSince(Instant limit);
}
