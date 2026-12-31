package com.joutio.presence.valueobject;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** À partir de quelle absence le retour d'un joueur s'annonce : passer d'une application à l'autre n'en est pas une. */
public interface VisitRules {

    VisitRules STANDARD = new StandardVisitRules();

    boolean announced(@Nullable Instant lastSeenAt, Instant now);
}
