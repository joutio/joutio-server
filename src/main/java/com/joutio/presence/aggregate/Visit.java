package com.joutio.presence.aggregate;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.entity.Connection;
import com.joutio.presence.event.VisitEvent.PlayerCameOnline;
import com.joutio.presence.event.VisitEvent.PlayerDisconnected;
import com.joutio.presence.event.VisitEvent.PlayerReconnected;
import com.joutio.presence.event.VisitEvent.PlayerWentOffline;
import com.joutio.presence.identifier.ConnectionIdentifier;
import com.joutio.presence.identifier.VisitIdentifier;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/**
 * La visite d'un joueur, sur tous ses appareils et toutes les instances. En ligne tant qu'une connexion est ouverte ; la dernière
 * fermée, la grâce court jusqu'à {@code leavesAt} : revenu avant, personne ne l'a vu partir ; sinon la visite s'achève.
 */
@Getter
public class Visit extends AbstractAggregateRoot<Visit> implements AggregateRoot<Visit, VisitIdentifier> {

    private final VisitIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private final @JoinColumn(name = "visit_id", nullable = false) List<Connection> connections;
    private @Nullable Instant leavesAt;
    private @Nullable Instant lastSeenAt;
    private @Version Long version;

    public Visit(PlayerIdentifier player) {
        this.id = new VisitIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.connections = new ArrayList<>();
    }

    public Visit open(Connection connection) {
        if (leavesAt != null) {
            leavesAt = null;
            registerEvent(new PlayerReconnected(id, player.getId()));
        } else if (!online()) {
            registerEvent(new PlayerCameOnline(id, player.getId(), lastSeenAt));
        }
        if (connections.stream().noneMatch(it -> it.getId().equals(connection.getId()))) {
            connections.add(connection);
        }
        return this;
    }

    /** La dernière connexion fermée ouvre la grâce. */
    public Visit close(ConnectionIdentifier connection, Instant graceEnd) {
        if (connections.removeIf(it -> it.getId().equals(connection)) && connections.isEmpty()) {
            leavesAt = graceEnd;
            registerEvent(new PlayerDisconnected(id, player.getId()));
        }
        return this;
    }

    /** Le compte n'a plus droit à ses connexions : chaque instance ferme les siennes à cette heure. */
    public Visit closeAll(Instant instant) {
        connections.forEach(connection -> connection.closeAt(instant));
        return this;
    }

    /** Sans effet si le joueur est revenu, ou si la visite est déjà finie. */
    public Visit end(Instant now) {
        if (over(now)) {
            leavesAt = null;
            lastSeenAt = now;
            registerEvent(new PlayerWentOffline(id, player.getId(), now));
        }
        return this;
    }

    public boolean over(Instant now) {
        return leavesAt != null && !leavesAt.isAfter(now);
    }

    public boolean online() {
        return !connections.isEmpty();
    }
}
