package com.joutio.presence.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** À partir de quelle absence le retour d'un joueur s'annonce : passer d'une application à l'autre n'en est pas une. */
public record VisitRules(Duration absence) implements ValueObject {

    public static final VisitRules STANDARD = new VisitRules(Duration.ofMinutes(15));

    public boolean announced(@Nullable Instant lastSeenAt, Instant now) {
        return lastSeenAt == null || !lastSeenAt.isAfter(now.minus(absence));
    }
}
