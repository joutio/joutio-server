package com.joutio.matchmaking.valueobject;

import java.time.Instant;

/** Un défi, un salon ou une recherche terminés restent lisibles un moment, le temps que chaque écran l'apprenne. */
public interface EndedRules {

    EndedRules STANDARD = new StandardEndedRules();

    Instant forgottenBefore(Instant now);
}
