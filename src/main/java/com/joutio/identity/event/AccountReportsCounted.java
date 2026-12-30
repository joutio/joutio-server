package com.joutio.identity.event;

import com.joutio.identity.identifier.AccountIdentifier;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

/** Les signalements qui visent un compte ont été comptés. Le module qui les reçoit l'implémente. */
public interface AccountReportsCounted extends DomainEvent {

    AccountIdentifier account();

    int open();

    int total();

    @Nullable Instant lastReportedAt();

    /** Croît à chaque comptage : une valeur plus ancienne que la dernière reçue est ignorée. */
    long revision();
}
