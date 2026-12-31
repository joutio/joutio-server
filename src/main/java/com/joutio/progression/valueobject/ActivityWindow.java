package com.joutio.progression.valueobject;

import com.joutio.progression.problem.PlayerProgressProblem.InvalidActivityRange;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** La fenêtre d'un calendrier de jours joués : dans l'ordre, et d'un an au plus. */
public record ActivityWindow(LocalDate from, LocalDate to) implements ValueObject {

    private static final int MAX_DAYS = 366;

    public ActivityWindow {
        if (from.isAfter(to) || ChronoUnit.DAYS.between(from, to) > MAX_DAYS) {
            throw new InvalidActivityRange();
        }
    }

    /** Sans fin, aujourd'hui ; sans début, 364 jours avant la fin. */
    public static ActivityWindow of(@Nullable LocalDate from, @Nullable LocalDate to, LocalDate today) {
        LocalDate end = Objects.requireNonNullElse(to, today);
        return new ActivityWindow(Objects.requireNonNullElseGet(from, () -> end.minusDays(364)), end);
    }
}
