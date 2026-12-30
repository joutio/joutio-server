package com.joutio.notification.service;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.scheduling.TaskScheduler;

/** Une notification échue quitte la boîte, même si aucun événement ne l'a retirée : chacune dans son propre fil. */
@Service
@RequiredArgsConstructor
class NotificationClockService {

    private final NotificationService notifications;
    private final TaskScheduler taskScheduler;

    @DomainEventHandler
    void on(SecondHasPassed event) {
        notifications.overdue().forEach(it -> taskScheduler.schedule(() -> notifications.expire(it), Instant.now()));
    }
}
