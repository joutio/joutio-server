package com.joutio.screen.service;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
import com.joutio.presence.event.VisitEvent.PlayerCameOnline;
import com.joutio.presence.service.PlayerQueueService;
import com.joutio.presence.service.VisitService;
import com.joutio.presence.valueobject.PlayerQueue;
import com.joutio.presence.valueobject.VisitRules;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Un joueur arrive en ligne : ceux qui le suivent et sont connectés l'apprennent, pour l'inviter à jouer. Rien n'est gardé, ni
 * envoyé aux absents. Une absence courte ne s'annonce pas : passer d'une application à l'autre coupe la connexion.
 */
@Service
@RequiredArgsConstructor
class ArrivalService {

    private final PlayerQueueService messages;
    private final FollowService follows;
    private final VisitService visits;
    private final PlayerRowService rows;
    private final Clock clock;

    @Async
    @TransactionalEventListener
    void on(PlayerCameOnline event) {
        if (!VisitRules.STANDARD.announced(event.lastSeenAt(), clock.instant())) {
            return;
        }
        Set<PlayerIdentifier> connected = visits.connected(follows.followersOf(event.player()));
        if (!connected.isEmpty()) {
            rows.of(List.of(event.player())).forEach(row -> connected.forEach(follower -> messages.send(follower, PlayerQueue.PRESENCE, row)));
        }
    }
}
