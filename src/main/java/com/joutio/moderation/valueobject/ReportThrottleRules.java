package com.joutio.moderation.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Combien d'envois d'un même formulaire un expéditeur peut faire. */
public record ReportThrottleRules(int sendings, Duration window) implements ValueObject {

    public static final ReportThrottleRules STANDARD = new ReportThrottleRules(5, Duration.ofHours(1));

    public boolean admits(int alreadySent) {
        return alreadySent < sendings;
    }

    public Instant countedFrom(Instant now) {
        return now.minus(window);
    }
}
