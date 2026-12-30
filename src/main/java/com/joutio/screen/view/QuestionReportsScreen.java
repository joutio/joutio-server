package com.joutio.screen.view;

import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.topic.valueobject.Choice;
import org.jspecify.annotations.Nullable;
import java.util.List;

/** Les signalements d'une question, avec la file des questions signalées du sujet. */
public record QuestionReportsScreen(TopicItem topic, List<QuestionIdentifier> queue, WorkshopQuestionView question, Choice correctAnswer,
                                    boolean suspended, @Nullable ReportedContentItem reported, List<OpenReportItem> open,
                                    List<ReasonCountItem> reasons, @Nullable ReportHistoryItem history,
                                    @Nullable QuestionReportIdentifier highlight) {}
