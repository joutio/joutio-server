package com.joutio.presence.entity;

import com.joutio.presence.aggregate.Server;
import com.joutio.presence.aggregate.Visit;
import com.joutio.presence.identifier.ConnectionIdentifier;
import com.joutio.presence.identifier.ServerIdentifier;
import java.time.Instant;
import lombok.Getter;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Entity;
import org.jspecify.annotations.Nullable;

/** Un appareil connecté, et l'instance qui tient sa connexion. */
@Getter
public class Connection implements Entity<Visit, ConnectionIdentifier> {

    private final ConnectionIdentifier id;
    private final Association<Server, ServerIdentifier> server;
    /** L'instance ferme la connexion à cette heure : la fin du jeton, ou plus tôt si le compte n'y a plus droit. */
    private @Nullable Instant closesAt;

    public Connection(ConnectionIdentifier id, ServerIdentifier server, @Nullable Instant closesAt) {
        this.id = id;
        this.server = Association.forId(server);
        this.closesAt = closesAt;
    }

    public void closeAt(Instant instant) {
        closesAt = instant;
    }
}
