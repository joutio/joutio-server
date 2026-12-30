package com.joutio.moderation.aggregate;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.moderation.entity.PlayerReport;
import com.joutio.moderation.event.PlayerReportEvent.PlayerReportReviewed;
import com.joutio.moderation.event.PlayerReportEvent.PlayerReported;
import com.joutio.moderation.event.PlayerReportEvent.PlayerReportsErased;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.identifier.ReportedPlayerIdentifier;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.moderation.valueobject.ReportOutcome;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/** Un joueur signalé, avec les signalements qui le visent. Aucune suspension n'en découle d'elle-même. */
@Getter
public class ReportedPlayer extends AbstractAggregateRoot<ReportedPlayer> implements AggregateRoot<ReportedPlayer, ReportedPlayerIdentifier> {

    private final ReportedPlayerIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private final @JoinColumn(name = "reported_player", nullable = false) @OrderBy("reportedAt") List<PlayerReport> reports = new ArrayList<>();
    /** Signalements reçus, clos ou effacés : ne fait que croître, et date chaque comptage. */
    private long revision;
    private @Version Long version;

    public ReportedPlayer(PlayerIdentifier player) {
        this.id = new ReportedPlayerIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
    }

    /** Un joueur n'a qu'un signalement ouvert sur un autre. */
    public ReportedPlayer report(PlayerIdentifier reporter, @Nullable String pseudonym, @Nullable GameIdentifier game,
                                 Set<PlayerReportReason> reasons, @Nullable String comment, Instant now) {
        if (reports.stream().anyMatch(it -> it.isOpen() && it.getReporter().pointsTo(reporter))) {
            return this;
        }
        PlayerReport report = new PlayerReport(reporter, pseudonym, game, reasons, comment, now);
        reports.add(report);
        registerEvent(new PlayerReported(id, report.getId(), player.getId(), open(), reports.size(), lastReportedAt(), ++revision));
        return this;
    }

    /** Sans effet sur un signalement déjà clos. */
    public ReportedPlayer resolve(PlayerReportIdentifier report, ReportOutcome outcome, PlayerIdentifier by, @Nullable String note, Instant now) {
        PlayerReport found = reports.stream().filter(it -> it.getId().equals(report)).findFirst().orElseThrow(ReportedPlayer::reportNotFound);
        if (found.isOpen()) {
            found.close(outcome, by, note, now);
            registerEvent(new PlayerReportReviewed(id, report, player.getId(), open(), reports.size(), lastReportedAt(), ++revision));
        }
        return this;
    }

    /** Tous les signalements ouverts d'un coup ; sans effet s'il n'y en a pas. */
    public ReportedPlayer close(ReportOutcome outcome, PlayerIdentifier by, @Nullable String note, Instant now) {
        for (PlayerReport report : reports.stream().filter(PlayerReport::isOpen).toList()) {
            resolve(report.getId(), outcome, by, note, now);
        }
        return this;
    }

    /** Le compte du signaleur est supprimé : ses signalements sont effacés. */
    public ReportedPlayer erase(PlayerIdentifier reporter) {
        if (reports.removeIf(it -> it.getReporter().pointsTo(reporter))) {
            registerEvent(new PlayerReportsErased(id, player.getId(), open(), reports.size(), lastReportedAt(), ++revision));
        }
        return this;
    }

    public int open() {
        return (int) reports.stream().filter(PlayerReport::isOpen).count();
    }

    /** Tous les signalements, du plus récent au plus ancien. */
    public List<PlayerReport> newestFirst() {
        return reports.stream().sorted(Comparator.comparing(PlayerReport::getReportedAt).reversed()).toList();
    }

    public static Problem reportNotFound() {
        return new Problem(HttpStatus.NOT_FOUND, "urn:joutio:user:reportNotFound", "This report does not exist");
    }

    private @Nullable Instant lastReportedAt() {
        return reports.stream().map(PlayerReport::getReportedAt).max(Comparator.naturalOrder()).orElse(null);
    }
}
