package com.joutio.identity.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.valueobject.ReinstatementReason;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.moments.MinuteHasPassed;
import org.springframework.scheduling.TaskScheduler;

/** Enregistre, à la minute, la fin des suspensions et des droits Premium échus ; le droit lui-même s'arrête à la date exacte. */
@Service
@RequiredArgsConstructor
class AccountTermService {

    private final AccountService accounts;
    private final TaskScheduler taskScheduler;

    @DomainEventHandler
    void on(MinuteHasPassed minute) {
        accounts.toReinstate().forEach(id -> soon(() -> accounts.reinstate(id, ReinstatementReason.EXPIRED, null, AccountIdentifier.SYSTEM)));
        accounts.withOverduePremium().forEach(id -> soon(() -> accounts.expirePremium(id)));
    }

    private void soon(Runnable end) {
        taskScheduler.schedule(end, Instant.now());
    }
}
