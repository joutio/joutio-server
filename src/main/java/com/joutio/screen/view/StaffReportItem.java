package com.joutio.screen.view;

import com.joutio.moderation.entity.QuestionReport;
import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.moderation.valueobject.QuestionReportReason;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.shared.valueobject.Language;
import java.time.Instant;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Un signalement tel que le staff le lit, avec la carte de son auteur, absente d'un compte supprimé. */
public record StaffReportItem(QuestionReportIdentifier reportId, @Nullable PlayerCard reporter, Set<QuestionReportReason> reasons,
                              @Nullable String comment, Language language, Instant createdAt, ReportStatus status) {

    public static StaffReportItem of(QuestionReport report, @Nullable PlayerCard reporter) {
        return new StaffReportItem(report.getId(), reporter, report.getReasons(), report.getComment(), report.getLanguage(),
                report.getReportedAt(), report.getStatus());
    }
}
