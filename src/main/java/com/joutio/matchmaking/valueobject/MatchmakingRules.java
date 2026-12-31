package com.joutio.matchmaking.valueobject;

import java.time.Instant;

/** Une recherche d'adversaire : sa durée, le temps que son écran s'affiche, et l'écart d'Elo accepté. */
public interface MatchmakingRules {

    MatchmakingRules STANDARD = new StandardMatchmakingRules();

    int ratingGap();

    Instant deadlineAt(Instant startedAt);

    Instant startedAt(Instant deadlineAt);

    /** Une recherche créée avant et jamais démarrée est abandonnée : l'app s'est fermée pendant le chargement. */
    Instant abandonedBefore(Instant now);
}
