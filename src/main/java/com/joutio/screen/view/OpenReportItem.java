package com.joutio.screen.view;

import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.moderation.valueobject.QuestionReportReason;
import com.joutio.shared.valueobject.Language;
import org.jspecify.annotations.Nullable;
import java.time.Instant;
import java.util.Set;

/** Un signalement ouvert, sans son auteur. */
public record OpenReportItem(QuestionReportIdentifier reportId, Set<QuestionReportReason> reasons, @Nullable String comment, Language language, Instant createdAt) {}
