package com.joutio.matchmaking.valueobject;

import java.time.Instant;

/** Une partie rapide : l'écart d'Elo avec une recherche, et l'appel des joueurs absents. */
public interface QuickMatchRules {

    QuickMatchRules STANDARD = new StandardQuickMatchRules();

    int ratingGap();

    /** Combien d'absents sont appelés par un même adversaire : un seul jouera avec lui. */
    int calls();

    /** Sans retour du joueur avant cet instant, sa partie rapide se ferme : il n'est appelé qu'une fois. */
    Instant answerBefore(Instant calledAt);
}
