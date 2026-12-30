package com.joutio.presence.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountSignedOut;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.aggregate.Visit;
import com.joutio.presence.configuration.PresenceProperties;
import com.joutio.presence.entity.Connection;
import com.joutio.presence.identifier.ConnectionIdentifier;
import com.joutio.presence.identifier.ServerIdentifier;
import com.joutio.presence.repository.Visits;
import com.joutio.shared.exception.ConcurrentChange;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

/** Qui est connecté, et depuis quand un joueur est parti. Deux appareils fermés au même instant achèvent la même visite. */
@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class VisitService {

    private final Visits visits;
    private final AccountService accounts;
    private final PresenceProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    public boolean online(PlayerIdentifier player) {
        return !connected(List.of(player)).isEmpty();
    }

    /** Ceux de ces joueurs qui sont connectés. */
    @Transactional(readOnly = true)
    public Set<PlayerIdentifier> connected(Collection<PlayerIdentifier> players) {
        return visits.findOnline(players.stream().map(Association::<Player, PlayerIdentifier>forId).toList()).stream()
                .map(Association::getId)
                .collect(Collectors.toSet());
    }

    /** Combien de joueurs sont connectés, sur toutes les instances. */
    @Transactional(readOnly = true)
    public int online() {
        return visits.countOnline();
    }

    /** Combien de joueurs sont venus depuis cette heure. */
    @Transactional(readOnly = true)
    public int seenSince(Instant since) {
        return visits.countSeenSince(since);
    }

    /** Quand ce joueur, sans connexion, sera considéré comme parti ; vide s'il est connecté ou déjà parti. */
    @Transactional(readOnly = true)
    public Optional<Instant> leavesAt(PlayerIdentifier player) {
        return visits.findByPlayer(Association.forId(player)).map(Visit::getLeavesAt);
    }

    @Transactional(readOnly = true)
    public Optional<Instant> lastSeenAt(PlayerIdentifier player) {
        return visits.findByPlayer(Association.forId(player)).map(Visit::getLastSeenAt);
    }

    /** La fin de la dernière visite de ces joueurs ; qui n'est jamais parti est absent. */
    @Transactional(readOnly = true)
    public Map<PlayerIdentifier, Instant> lastSeen(Collection<PlayerIdentifier> players) {
        return visits.findByPlayerInAndLastSeenAtIsNotNull(players.stream().map(Association::<Player, PlayerIdentifier>forId).toList()).stream()
                .collect(Collectors.toMap(visit -> visit.getPlayer().getId(), Visit::getLastSeenAt));
    }

    void open(PlayerIdentifier player, Connection connection) {
        visits.save(visits.findForChangeByPlayer(Association.forId(player)).orElseGet(() -> new Visit(player)).open(connection));
    }

    /** Une coupure plus courte que la grâce ne se voit pas. */
    void close(ConnectionIdentifier connection) {
        visits.findForChangeByConnection(connection)
                .ifPresent(visit -> visits.save(visit.close(connection, clock.instant().plus(properties.grace()))));
    }

    /** Un compte supprimé ne laisse pas de visite derrière lui. */
    void end(PlayerIdentifier player) {
        Instant now = clock.instant();
        visits.findForChangeByPlayer(Association.forId(player)).filter(visit -> visit.over(now)).ifPresent(visit -> {
            if (accounts.find(new AccountIdentifier(player.id())).isPresent()) {
                visits.save(visit.end(now));
            } else {
                visits.delete(visit);
            }
        });
    }

    @Transactional(readOnly = true)
    List<PlayerIdentifier> leaving() {
        return visits.findPlayersLeaving(clock.instant()).stream().map(Association::getId).toList();
    }

    @Transactional(readOnly = true)
    List<ConnectionIdentifier> toClose(ServerIdentifier server) {
        return visits.findConnectionsToClose(Association.forId(server), clock.instant());
    }

    /** Les connexions que tenait une instance disparue. */
    @Transactional(readOnly = true)
    List<ConnectionIdentifier> abandoned() {
        return visits.findConnectionsWithoutServer().stream().map(ConnectionIdentifier::new).toList();
    }

    @ApplicationModuleListener
    void on(AccountSuspended event) {
        closeAll(event.account());
    }

    @ApplicationModuleListener
    void on(AccountSignedOut event) {
        closeAll(event.account());
    }

    /** Encore connecté, sa visite s'efface une fois ses connexions fermées. */
    @ApplicationModuleListener
    void on(AccountDeleted event) {
        closeAll(event.account());
        visits.findByPlayer(player(event.account())).filter(visit -> !visit.online() && visit.getLeavesAt() == null).ifPresent(visits::delete);
    }

    /** Un instant après : les signaux du même changement partent d'abord, et l'app apprend pourquoi. */
    private void closeAll(AccountIdentifier account) {
        visits.findForChangeByPlayer(player(account)).filter(Visit::online)
                .ifPresent(visit -> visits.save(visit.closeAll(clock.instant().plus(properties.closingDelay()))));
    }

    private static Association<Player, PlayerIdentifier> player(AccountIdentifier account) {
        return Association.forId(new PlayerIdentifier(account.id()));
    }
}
