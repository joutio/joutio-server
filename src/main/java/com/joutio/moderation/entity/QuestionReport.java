package com.joutio.moderation.entity;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.aggregate.Game;
import com.joutio.moderation.aggregate.ReportedQuestion;
import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.moderation.valueobject.PlayedQuestion;
import com.joutio.moderation.valueobject.QuestionReportReason;
import com.joutio.moderation.valueobject.QuestionReportReasons;
import com.joutio.moderation.valueobject.ReportComment;
import com.joutio.moderation.valueobject.ReportOutcome;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.Choice;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Entity;
import org.jspecify.annotations.Nullable;

/** Le signalement d'une question par un joueur, avec la question telle qu'il l'a jouée. */
@Getter
public class QuestionReport implements Entity<ReportedQuestion, QuestionReportIdentifier> {

    private final QuestionReportIdentifier id;
    private final Association<Player, PlayerIdentifier> reporter;
    private final Association<Game, GameIdentifier> game;
    private final @ElementCollection @Enumerated(EnumType.STRING) Set<QuestionReportReason> reasons;
    private final @Nullable String comment;
    private final @Enumerated(EnumType.STRING) Language language;
    private final String playedText;
    private final @Nullable String playedImageUrl;
    private final @Enumerated(EnumType.STRING) Choice playedCorrectAnswer;
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "choice") Map<Choice, String> playedAnswers;
    private @Enumerated(EnumType.STRING) ReportStatus status = ReportStatus.OPEN;
    private final Instant reportedAt;
    private @Nullable Association<Player, PlayerIdentifier> reviewedBy;
    private @Nullable Instant reviewedAt;
    private @Nullable String note;

    public QuestionReport(PlayerIdentifier reporter, PlayedQuestion played, QuestionReportReasons reasons, @Nullable ReportComment comment,
                          Instant now) {
        this.id = new QuestionReportIdentifier(UUID.randomUUID());
        this.reporter = Association.forId(reporter);
        this.game = Association.forId(played.game());
        this.reasons = EnumSet.copyOf(reasons.values());
        this.comment = comment == null ? null : comment.text();
        this.language = played.language();
        this.playedText = played.text();
        this.playedImageUrl = played.imageUrl();
        this.playedCorrectAnswer = played.correct();
        this.playedAnswers = new EnumMap<>(played.answers());
        this.reportedAt = now;
    }

    public PlayedQuestion played() {
        return new PlayedQuestion(game.getId(), language, playedText, playedAnswers, playedCorrectAnswer, playedImageUrl);
    }

    public boolean isOpen() {
        return status == ReportStatus.OPEN;
    }

    /** Compte pour la suspension : tout sauf un signalement fondé, déjà traité par une correction. */
    public boolean countsSince(Instant from) {
        return status != ReportStatus.RESOLVED && reportedAt.isAfter(from);
    }

    public void close(ReportOutcome outcome, PlayerIdentifier by, @Nullable String note, Instant now) {
        this.status = outcome == ReportOutcome.RESOLVED ? ReportStatus.RESOLVED : ReportStatus.DISMISSED;
        this.reviewedBy = Association.forId(by);
        this.reviewedAt = now;
        this.note = note;
    }
}
