package com.joutio.matchmaking.service;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.scheduling.TaskScheduler;

/** Chaque seconde, chaque recherche en cours a sa chance, dans son propre fil. */
@Service
@RequiredArgsConstructor
class MatchmakingClockService {

    private final MatchmakingService matchmakings;
    private final TaskScheduler taskScheduler;

    @DomainEventHandler
    void on(SecondHasPassed second) {
        matchmakings.searching().forEach(it -> taskScheduler.schedule(() -> matchmakings.advance(it), Instant.now()));
    }
}
