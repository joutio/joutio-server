package com.joutio.moderation.event;

import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.moderation.identifier.ReportedQuestionIdentifier;
import com.joutio.topic.event.QuestionReportedTooOften;
import com.joutio.topic.event.QuestionReportsCounted;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive aux signalements d'une question. */
public sealed interface QuestionReportEvent extends DomainEvent {

    ReportedQuestionIdentifier reportedQuestion();

    QuestionIdentifier question();

    TopicIdentifier topic();

    record QuestionReported(ReportedQuestionIdentifier reportedQuestion, QuestionReportIdentifier report, QuestionIdentifier question,
                            TopicIdentifier topic, int open, long revision, Instant reportedAt)
            implements QuestionReportEvent, QuestionReportsCounted {}

    record QuestionReportResolved(ReportedQuestionIdentifier reportedQuestion, QuestionReportIdentifier report, QuestionIdentifier question,
                                  TopicIdentifier topic, int open, long revision)
            implements QuestionReportEvent, QuestionReportsCounted {}

    record QuestionReportDismissed(ReportedQuestionIdentifier reportedQuestion, QuestionReportIdentifier report, QuestionIdentifier question,
                                   TopicIdentifier topic, int open, long revision)
            implements QuestionReportEvent, QuestionReportsCounted {}

    /** Les signalements d'un compte supprimé sont effacés. */
    record QuestionReportsErased(ReportedQuestionIdentifier reportedQuestion, QuestionIdentifier question, TopicIdentifier topic,
                                 int open, long revision)
            implements QuestionReportEvent, QuestionReportsCounted {}

    record QuestionReportThresholdReached(ReportedQuestionIdentifier reportedQuestion, QuestionIdentifier question, TopicIdentifier topic,
                                          String note, Instant reportedAt)
            implements QuestionReportEvent, QuestionReportedTooOften {}
}
