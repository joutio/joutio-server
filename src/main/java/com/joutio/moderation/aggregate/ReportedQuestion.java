package com.joutio.moderation.aggregate;

import com.joutio.moderation.entity.QuestionReport;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReportDismissed;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReportResolved;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReportThresholdReached;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReported;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReportsErased;
import com.joutio.moderation.identifier.ReportedQuestionIdentifier;
import com.joutio.moderation.valueobject.PlayedQuestion;
import com.joutio.moderation.valueobject.QuestionReportReasons;
import com.joutio.moderation.valueobject.ReportComment;
import com.joutio.moderation.valueobject.ReportOutcome;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Une question signalée, avec ses signalements : c'est ce qui se compte et se ferme. */
@Getter
public class ReportedQuestion extends AbstractAggregateRoot<ReportedQuestion> implements AggregateRoot<ReportedQuestion, ReportedQuestionIdentifier> {

    /** Les signaleurs différents, sur la fenêtre, qui font suspendre la question. */
    private static final int THRESHOLD = 3;

    private final ReportedQuestionIdentifier id;
    private final Association<Question, QuestionIdentifier> question;
    private final Association<Topic, TopicIdentifier> topic;
    private final @Nullable Association<Player, PlayerIdentifier> author;
    private final @JoinColumn(name = "reported_question", nullable = false) @OrderBy("reportedAt") List<QuestionReport> reports = new ArrayList<>();
    /** Signalements reçus, clos ou effacés : ne fait que croître, et date chaque comptage. */
    private long revision;
    private @Version Long version;

    public ReportedQuestion(QuestionIdentifier question, TopicIdentifier topic, PlayerIdentifier author) {
        this.id = new ReportedQuestionIdentifier(UUID.randomUUID());
        this.question = Association.forId(question);
        this.topic = Association.forId(topic);
        this.author = Association.forId(author);
    }

    /**
     * Un joueur n'a qu'un signalement ouvert sur la question. La règle de suspension est ici ; la suspension appartient à
     * topic. Les signalements antérieurs à {@code countedFrom} ne comptent plus.
     */
    public ReportedQuestion report(PlayerIdentifier reporter, PlayedQuestion played, QuestionReportReasons reasons,
                                   @Nullable ReportComment comment, Instant countedFrom, Instant now) {
        if (reports.stream().anyMatch(it -> it.isOpen() && it.getReporter().pointsTo(reporter))) {
            return this;
        }
        QuestionReport report = new QuestionReport(reporter, played, reasons, comment, now);
        reports.add(report);
        registerEvent(new QuestionReported(id, report.getId(), question.getId(), topic.getId(), open(), ++revision, now));
        long reporters = reports.stream().filter(it -> it.countsSince(countedFrom)).map(QuestionReport::getReporter).distinct().count();
        if (reporters >= THRESHOLD) {
            registerEvent(new QuestionReportThresholdReached(id, question.getId(), topic.getId(),
                    reporters + " signalements distincts en 7 jour(s)", now));
        }
        return this;
    }

    /** Tous les signalements ouverts d'un coup ; sans effet s'il n'y en a pas. */
    public ReportedQuestion close(ReportOutcome outcome, PlayerIdentifier by, @Nullable String note, Instant now) {
        for (QuestionReport report : openReports()) {
            report.close(outcome, by, note, now);
            registerEvent(outcome == ReportOutcome.RESOLVED
                    ? new QuestionReportResolved(id, report.getId(), question.getId(), topic.getId(), open(), ++revision)
                    : new QuestionReportDismissed(id, report.getId(), question.getId(), topic.getId(), open(), ++revision));
        }
        return this;
    }

    /** Le compte du signaleur est supprimé : ses signalements sont effacés. */
    public ReportedQuestion erase(PlayerIdentifier reporter) {
        if (reports.removeIf(it -> it.getReporter().pointsTo(reporter))) {
            registerEvent(new QuestionReportsErased(id, question.getId(), topic.getId(), open(), ++revision));
        }
        return this;
    }

    public int open() {
        return (int) reports.stream().filter(QuestionReport::isOpen).count();
    }

    /** Les signalements ouverts, du plus récent au plus ancien. */
    public List<QuestionReport> openReports() {
        return reports.stream().filter(QuestionReport::isOpen).sorted(Comparator.comparing(QuestionReport::getReportedAt).reversed()).toList();
    }

    /** Tous les signalements, du plus récent au plus ancien. */
    public List<QuestionReport> newestFirst() {
        return reports.stream().sorted(Comparator.comparing(QuestionReport::getReportedAt).reversed()).toList();
    }

    public Optional<Instant> lastReportedAt() {
        return reports.stream().map(QuestionReport::getReportedAt).max(Comparator.naturalOrder());
    }
}
