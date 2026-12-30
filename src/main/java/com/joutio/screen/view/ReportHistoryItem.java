package com.joutio.screen.view;

import com.joutio.moderation.entity.QuestionReport;
import com.joutio.moderation.valueobject.ReportStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Les signalements déjà traités d'une question. */
public record ReportHistoryItem(int closedCount, ReportStatus lastOutcome, Instant lastReviewedAt) {

    /** Rien tant qu'aucun signalement n'est clos. */
    public static @Nullable ReportHistoryItem of(Collection<QuestionReport> reports) {
        List<QuestionReport> closed = reports.stream().filter(it -> !it.isOpen()).toList();
        return closed.stream()
                .max(Comparator.comparing(it -> Objects.requireNonNull(it.getReviewedAt())))
                .map(last -> new ReportHistoryItem(closed.size(), last.getStatus(), Objects.requireNonNull(last.getReviewedAt())))
                .orElse(null);
    }
}
