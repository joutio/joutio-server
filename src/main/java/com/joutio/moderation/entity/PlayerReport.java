package com.joutio.moderation.entity;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.moderation.aggregate.ReportedPlayer;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.moderation.valueobject.ReportContext;
import com.joutio.moderation.valueobject.ReportOutcome;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Entity;
import org.jspecify.annotations.Nullable;

/** Le signalement d'un joueur par un autre, avec le pseudonyme qu'il portait. */
@Getter
public class PlayerReport implements Entity<ReportedPlayer, PlayerReportIdentifier> {

    private final PlayerReportIdentifier id;
    private final Association<Player, PlayerIdentifier> reporter;
    private final @Nullable String reportedPseudonym;
    private final @Enumerated(EnumType.STRING) ReportContext context;
    private final @Nullable Association<Game, GameIdentifier> game;
    private final @ElementCollection @Enumerated(EnumType.STRING) Set<PlayerReportReason> reasons;
    private final @Nullable String comment;
    private @Enumerated(EnumType.STRING) ReportStatus status = ReportStatus.OPEN;
    private final Instant reportedAt;
    private @Nullable Association<Player, PlayerIdentifier> reviewedBy;
    private @Nullable Instant reviewedAt;
    private @Nullable String note;

    public PlayerReport(PlayerIdentifier reporter, @Nullable String reportedPseudonym, @Nullable GameIdentifier game,
                        Set<PlayerReportReason> reasons, @Nullable String comment, Instant now) {
        this.id = new PlayerReportIdentifier(UUID.randomUUID());
        this.reporter = Association.forId(reporter);
        this.reportedPseudonym = reportedPseudonym;
        this.context = game == null ? ReportContext.PROFILE : ReportContext.GAME;
        this.game = game == null ? null : Association.forId(game);
        this.reasons = EnumSet.copyOf(reasons);
        this.comment = comment == null || comment.isBlank() ? null : comment.strip();
        this.reportedAt = now;
    }

    public boolean isOpen() {
        return status == ReportStatus.OPEN;
    }

    public void close(ReportOutcome outcome, PlayerIdentifier by, @Nullable String note, Instant now) {
        this.status = outcome == ReportOutcome.RESOLVED ? ReportStatus.RESOLVED : ReportStatus.DISMISSED;
        this.reviewedBy = Association.forId(by);
        this.reviewedAt = now;
        this.note = note;
    }
}
