package com.joutio.matchmaking.service;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.scheduling.TaskScheduler;

/** Chaque seconde, chaque salon échu expire dans son propre fil. */
@Service
@RequiredArgsConstructor
class RoomClockService {

    private final RoomService rooms;
    private final TaskScheduler taskScheduler;

    @DomainEventHandler
    void on(SecondHasPassed second) {
        rooms.overdue().forEach(it -> taskScheduler.schedule(() -> rooms.expire(it), Instant.now()));
    }
}
