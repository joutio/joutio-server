package com.joutio.matchmaking.service;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.scheduling.TaskScheduler;

/** Chaque seconde, car une revanche n'attend que dix secondes : chaque défi échu expire dans son propre fil. */
@Service
@RequiredArgsConstructor
class ChallengeClockService {

    private final ChallengeService challenges;
    private final TaskScheduler taskScheduler;

    @DomainEventHandler
    void on(SecondHasPassed event) {
        challenges.overdue().forEach(it -> taskScheduler.schedule(() -> challenges.expire(it), Instant.now()));
    }
}
