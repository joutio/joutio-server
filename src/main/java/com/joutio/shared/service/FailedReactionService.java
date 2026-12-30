package com.joutio.shared.service;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.events.AbandonedEventPublications;
import org.springframework.modulith.events.CompletedEventPublications;
import org.springframework.modulith.events.FailedEventPublications;
import org.springframework.modulith.events.ResubmissionOptions;
import org.springframework.modulith.moments.HourHasPassed;
import org.springframework.modulith.moments.MinuteHasPassed;

/**
 * Relance chaque minute les réactions en échec, et compte celles que Spring Modulith a mises de côté après 20 essais (ABANDONED) :
 * elles restent en base jusqu'à ce qu'on les relance. Les réactions réussies s'effacent après une heure.
 */
@Service
class FailedReactionService {

    private final FailedEventPublications failed;
    private final AbandonedEventPublications abandoned;
    private final CompletedEventPublications completed;
    private final AtomicInteger count;

    FailedReactionService(FailedEventPublications failed, AbandonedEventPublications abandoned, CompletedEventPublications completed,
                          MeterRegistry meters) {
        this.failed = failed;
        this.abandoned = abandoned;
        this.completed = completed;
        this.count = meters.gauge("joutio.reactions.abandoned", new AtomicInteger());
    }

    /** Une instance à la fois : le registre laisserait deux instances relancer ensemble la même réaction. */
    @SchedulerLock(name = "failed-reactions", lockAtMostFor = "1m")
    @DomainEventHandler
    void on(MinuteHasPassed minute) {
        failed.resubmit(ResubmissionOptions.defaults());
    }

    @DomainEventHandler
    void count(MinuteHasPassed minute) {
        count.set(abandoned.findAll().size());
    }

    @DomainEventHandler
    void on(HourHasPassed hour) {
        completed.deletePublicationsOlderThan(Duration.ofHours(1));
    }
}
