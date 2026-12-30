package com.joutio.presence.aggregate;

import com.joutio.presence.identifier.ServerIdentifier;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;

/** Une instance de l'application, tant qu'elle donne signe de vie. Effacée, ses connexions ne comptent plus. */
@Getter
public class Server implements AggregateRoot<Server, ServerIdentifier> {

    private final ServerIdentifier id;
    private Instant aliveAt;
    private @Version Long version;

    public Server(Instant now) {
        this.id = new ServerIdentifier(UUID.randomUUID());
        this.aliveAt = now;
    }

    public Server beat(Instant now) {
        aliveAt = now;
        return this;
    }
}
