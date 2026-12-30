package com.joutio.topic.event;

import com.joutio.topic.identifier.QuestionIdentifier;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;

/** Assez de joueurs signalent une question pour la retirer du jeu. Le module qui les reçoit l'implémente. */
public interface QuestionReportedTooOften extends DomainEvent {

    QuestionIdentifier question();

    String note();

    /** L'heure du dernier signalement compté : une question réactivée depuis n'est pas suspendue de nouveau. */
    Instant reportedAt();
}
