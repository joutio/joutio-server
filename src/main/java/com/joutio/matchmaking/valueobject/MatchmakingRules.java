package com.joutio.matchmaking.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Une recherche d'adversaire : sa durée, le temps que son écran s'affiche, et l'écart d'Elo accepté. */
public record MatchmakingRules(Duration search, Duration preparation, int ratingGap) implements ValueObject {

    public static final MatchmakingRules STANDARD = new MatchmakingRules(Duration.ofSeconds(10), Duration.ofMinutes(1), 400);

    public Instant deadlineAt(Instant startedAt) {
        return startedAt.plus(search);
    }

    /** Une recherche créée avant et jamais démarrée est abandonnée : l'app s'est fermée pendant le chargement. */
    public Instant abandonedBefore(Instant now) {
        return now.minus(preparation);
    }

    public Instant startedAt(Instant deadlineAt) {
        return deadlineAt.minus(search);
    }
}
