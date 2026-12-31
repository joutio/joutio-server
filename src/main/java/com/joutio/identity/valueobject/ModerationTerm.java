package com.joutio.identity.valueobject;

import com.joutio.identity.problem.AccountProblem.InvalidModerationTerm;
import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** La durée d'une suspension ou d'un droit Premium : d'une heure à 3 650 jours. Sans limite, il n'y a pas de durée. */
public record ModerationTerm(Duration duration) implements ValueObject {

    private static final long MAX_DAYS = 3650;

    public ModerationTerm {
        if (duration.compareTo(Duration.ofHours(1)) < 0 || duration.compareTo(Duration.ofDays(MAX_DAYS)) > 0) {
            throw new InvalidModerationTerm(MAX_DAYS);
        }
    }

    public Instant endsAt(Instant startedAt) {
        return startedAt.plus(duration);
    }
}
