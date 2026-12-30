package com.joutio.presence.service;

import com.joutio.presence.aggregate.Server;
import com.joutio.presence.configuration.PresenceProperties;
import com.joutio.presence.identifier.ServerIdentifier;
import com.joutio.presence.repository.Servers;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
class ServerService {

    private final Servers servers;
    private final PresenceProperties properties;
    private final Clock clock;

    ServerIdentifier open() {
        return servers.save(new Server(clock.instant())).getId();
    }

    /** Faux si une autre instance a effacé celle-ci, restée trop longtemps silencieuse. */
    boolean beat(ServerIdentifier id) {
        return servers.findById(id).map(server -> servers.save(server.beat(clock.instant()))).isPresent();
    }

    void close(ServerIdentifier id) {
        servers.findById(id).ifPresent(servers::delete);
    }

    void forgetSilent() {
        servers.deleteSilentSince(clock.instant().minus(properties.silence()));
    }
}
