package com.joutio.screen.view;

import com.joutio.moderation.valueobject.QuestionReportReason;
import com.joutio.moderation.entity.QuestionReport;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Un motif de signalement et le nombre de signalements qui le citent. */
public record ReasonCountItem(QuestionReportReason reason, int count) {

    /** Les motifs, du plus cité, puis dans l'ordre du catalogue. */
    public static List<ReasonCountItem> of(Collection<QuestionReport> reports) {
        Map<QuestionReportReason, Integer> counts = new EnumMap<>(QuestionReportReason.class);
        reports.forEach(report -> report.getReasons().forEach(reason -> counts.merge(reason, 1, Integer::sum)));
        return counts.entrySet().stream()
                .map(entry -> new ReasonCountItem(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingInt(ReasonCountItem::count).reversed().thenComparing(ReasonCountItem::reason))
                .toList();
    }
}
