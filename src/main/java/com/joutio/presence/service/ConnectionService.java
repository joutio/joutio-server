package com.joutio.presence.service;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.configuration.PresenceProperties;
import com.joutio.presence.entity.Connection;
import com.joutio.presence.identifier.ConnectionIdentifier;
import com.joutio.presence.identifier.ServerIdentifier;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.broker.BrokerAvailabilityEvent;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Les connexions que tient cette instance. Chaque seconde, elle donne signe de vie, ferme celles qui n'ont plus lieu d'être
 * (jeton expiré, compte suspendu, supprimé ou déconnecté), puis achève les visites, y compris celles d'une instance disparue.
 *
 * <p>Elle ne déclare personne parti sans avoir elle-même tenu l'antenne pendant toute la grâce : après un redémarrage ou une
 * panne de la base ou du courtier, chacun a le temps de revenir.
 */
@Service
public class ConnectionService implements SmartLifecycle {

    private final ServerService servers;
    private final VisitService visits;
    private final SimpUserRegistry sessions;
    private final MessageChannel outbound;
    private final PresenceProperties properties;
    private final Clock clock;

    private volatile @Nullable ServerIdentifier server;
    private volatile Instant aliveAt = Instant.MIN;
    /** Depuis quand cette instance et le courtier répondent sans interruption ; nul si le courtier est perdu. */
    private volatile @Nullable Instant watchingSince;

    ConnectionService(ServerService servers, VisitService visits, @Lazy SimpUserRegistry sessions,
                      @Lazy @Qualifier("clientOutboundChannel") MessageChannel outbound, PresenceProperties properties, Clock clock) {
        this.servers = servers;
        this.visits = visits;
        this.sessions = sessions;
        this.outbound = outbound;
        this.properties = properties;
        this.clock = clock;
    }

    /** Avant le serveur web, qui démarre dans les dernières phases et s'arrête dans les premières. */
    @Override
    public void start() {
        server = servers.open();
        aliveAt = clock.instant();
    }

    @Override
    public void stop() {
        servers.close(server);
        server = null;
    }

    @Override
    public boolean isRunning() {
        return server != null;
    }

    @Override
    public int getPhase() {
        return 0;
    }

    public void open(PlayerIdentifier player, String session, @Nullable Instant expiresAt) {
        visits.open(player, new Connection(identifier(session), server, expiresAt));
    }

    @EventListener
    void on(SessionDisconnectEvent event) {
        visits.close(identifier(event.getSessionId()));
    }

    @EventListener
    void on(BrokerAvailabilityEvent event) {
        watchingSince = event.isBrokerAvailable() ? clock.instant() : null;
    }

    @DomainEventHandler
    void on(SecondHasPassed second) {
        ServerIdentifier current = server;
        if (current == null) {
            return;
        }
        beat(current);
        visits.toClose(server).forEach(this::close);
        if (watching()) {
            servers.forgetSilent();
            visits.abandoned().forEach(visits::close);
            visits.leaving().forEach(visits::end);
        }
    }

    /** Effacée par une autre instance, celle-ci repart sous un nouveau nom et fait revenir ses joueurs. */
    private void beat(ServerIdentifier current) {
        boolean known = servers.beat(current);
        Instant now = clock.instant();
        if (watchingSince != null && aliveAt.isBefore(now.minus(properties.silence()))) {
            watchingSince = now;
        }
        aliveAt = now;
        if (!known) {
            server = servers.open();
            sessions.getUsers().forEach(user -> user.getSessions().forEach(session -> disconnect(session.getId())));
        }
    }

    private boolean watching() {
        Instant since = watchingSince;
        return since != null && Duration.between(since, clock.instant()).compareTo(properties.grace()) >= 0;
    }

    private void close(ConnectionIdentifier connection) {
        disconnect(connection.id().toString());
        visits.close(connection);
    }

    /** Spring ferme la connexion après une trame {@code ERROR}. */
    private void disconnect(String session) {
        StompHeaderAccessor frame = StompHeaderAccessor.create(StompCommand.ERROR);
        frame.setSessionId(session);
        frame.setMessage("This connection is over");
        outbound.send(MessageBuilder.createMessage(new byte[0], frame.getMessageHeaders()));
    }

    private static ConnectionIdentifier identifier(String session) {
        return new ConnectionIdentifier(UUID.fromString(session));
    }
}
