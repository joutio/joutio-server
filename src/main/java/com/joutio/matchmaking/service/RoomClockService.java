package com.joutio.matchmaking.service;

import com.joutio.matchmaking.event.RoomEvent.RoomScheduled;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Lance les parties à l'heure annoncée aux joueurs ; un minuteur perdu (redémarrage, base coupée) est rattrapé à la
 * seconde suivante. Chaque seconde, chaque salon échu expire.
 */
@Service
@RequiredArgsConstructor
class RoomClockService {

    private final RoomService rooms;
    private final TaskScheduler taskScheduler;

    @TransactionalEventListener
    void on(RoomScheduled event) {
        start(event.room(), event.startsAt());
    }

    @DomainEventHandler
    void on(SecondHasPassed second) {
        rooms.starting().forEach(it -> start(it, Instant.now()));
        rooms.overdue().forEach(it -> taskScheduler.schedule(() -> rooms.expire(it), Instant.now()));
    }

    /** Chaque salon dans son propre fil : un salon en erreur ne retarde pas les autres. */
    private void start(RoomIdentifier room, Instant at) {
        taskScheduler.schedule(() -> rooms.start(room), at);
    }
}
