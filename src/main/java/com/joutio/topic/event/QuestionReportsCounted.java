package com.joutio.topic.event;

import com.joutio.topic.identifier.QuestionIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Les signalements ouverts d'une question ont été comptés. Le module qui les reçoit l'implémente. */
public interface QuestionReportsCounted extends DomainEvent {

    QuestionIdentifier question();

    int open();

    /** Croît à chaque comptage : une valeur plus ancienne que la dernière reçue est ignorée. */
    long revision();
}
