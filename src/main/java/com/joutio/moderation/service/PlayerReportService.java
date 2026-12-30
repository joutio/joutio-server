package com.joutio.moderation.service;

import com.joutio.identity.aggregate.Account;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import com.joutio.shared.exception.Problem;
import org.springframework.http.HttpStatus;
import org.jmolecules.ddd.types.Association;
import org.springframework.modulith.events.ApplicationModuleListener;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.moderation.aggregate.ReportedPlayer;
import com.joutio.moderation.entity.PlayerReport;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.identifier.ReportedPlayerIdentifier;
import com.joutio.moderation.repository.ReportedPlayers;
import com.joutio.moderation.valueobject.PlayerReasonCount;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.moderation.valueobject.ReportOutcome;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.player.service.PlayerService;
import java.util.Set;
import java.util.stream.Collectors;
import org.hibernate.Hibernate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class PlayerReportService {

    private final ReportedPlayers reportedPlayers;
    private final AccountService accounts;
    private final PlayerService players;
    private final GameService games;
    private final Clock clock;

    /** Depuis la fiche d'un joueur, ou depuis une partie finie qui les opposait. */
    public void report(PlayerIdentifier reporter, PlayerIdentifier target, Set<PlayerReportReason> reasons, @Nullable String comment,
                       @Nullable GameIdentifier game) {
        requireReportable(reporter, target);
        if (game != null) {
            requireOpponents(game, reporter, target);
        }
        ReportedPlayer reported = reportedPlayers.findByPlayer(Association.forId(target)).orElseGet(() -> new ReportedPlayer(target));
        String pseudonym = players.find(target).map(it -> it.getPseudonym().pseudonym()).orElse(null);
        reportedPlayers.save(reported.report(reporter, pseudonym, game, reasons, comment, clock.instant()));
    }

    /** La décision du staff sur un signalement ; {@code thread} désigne le joueur signalé. */
    public void resolve(ReportedPlayerIdentifier thread, PlayerReportIdentifier report, ReportOutcome outcome, @Nullable String note,
                        PlayerIdentifier by) {
        ReportedPlayer reported = reportedPlayers.findById(thread).orElseThrow(ReportedPlayer::reportNotFound);
        reportedPlayers.save(reported.resolve(report, outcome, by, note, clock.instant()));
    }

    /** La même décision du staff sur tous les signalements ouverts d'un joueur ; rien s'il n'y en a pas. */
    public void close(PlayerIdentifier player, ReportOutcome outcome, @Nullable String note, PlayerIdentifier by) {
        account(player);
        reportedPlayers.findByPlayer(Association.forId(player)).ifPresent(it -> reportedPlayers.save(it.close(outcome, by, note, clock.instant())));
    }

    /** Les signalements qui visent ce joueur. */
    @Transactional(readOnly = true)
    public Optional<ReportedPlayer> find(PlayerIdentifier player) {
        Optional<ReportedPlayer> reported = reportedPlayers.findByPlayer(Association.forId(player));
        reported.ifPresent(found -> found.getReports().forEach(it -> Hibernate.initialize(it.getReasons())));
        return reported;
    }

    /** Le fil de ses signalements, que désigne une décision du staff. */
    @Transactional(readOnly = true)
    public Optional<ReportedPlayerIdentifier> thread(PlayerIdentifier player) {
        return reportedPlayers.findByPlayer(Association.forId(player)).map(ReportedPlayer::getId);
    }

    /** Les signalements qui le visent, ouverts ou clos, les plus récents d'abord ; {@code reason} ne garde que ceux qui citent ce motif. */
    @Transactional(readOnly = true)
    public Page<PlayerReport> reports(PlayerIdentifier player, boolean closed, @Nullable PlayerReportReason reason, Pageable page) {
        return reportedPlayers.findReports(Association.forId(player), statuses(closed),
                reason == null ? EnumSet.allOf(PlayerReportReason.class) : EnumSet.of(reason), page);
    }

    @Transactional(readOnly = true)
    public int count(PlayerIdentifier player, boolean closed) {
        return reportedPlayers.countReports(Association.forId(player), statuses(closed));
    }

    /** Les motifs de ses signalements, ouverts ou clos, du plus cité au moins cité. */
    @Transactional(readOnly = true)
    public List<PlayerReasonCount> reasons(PlayerIdentifier player, boolean closed) {
        return reportedPlayers.countReasons(Association.forId(player), statuses(closed));
    }

    /** Les joueurs signalés pour un de ces motifs ; {@code openOnly} ne regarde que les signalements ouverts. */
    @Transactional(readOnly = true)
    public Set<PlayerIdentifier> reportedFor(Set<PlayerReportReason> reasons, boolean openOnly) {
        return reportedPlayers.findReportedFor(reasons, openOnly ? statuses(false) : EnumSet.allOf(ReportStatus.class)).stream()
                .map(it -> it.getPlayer().getId())
                .collect(Collectors.toSet());
    }

    /** Le joueur que vise ce signalement. */
    @Transactional(readOnly = true)
    public Optional<PlayerIdentifier> target(PlayerReportIdentifier report) {
        return reportedPlayers.findByReport(report).map(it -> it.getPlayer().getId());
    }

    /** Les joueurs qui ont un signalement ouvert, lus dans les signalements eux-mêmes : juste dès la décision. */
    @Transactional(readOnly = true)
    public long openPlayers() {
        return reportedPlayers.countPlayers(ReportStatus.OPEN);
    }

    /** Ses signalements sont effacés, et ceux qui le visent. */
    @ApplicationModuleListener
    void on(AccountDeleted event) {
        PlayerIdentifier player = new PlayerIdentifier(event.account().id());
        reportedPlayers.findByPlayer(Association.forId(player)).ifPresent(reportedPlayers::delete);
        reportedPlayers.findByReporter(Association.forId(player)).forEach(it -> reportedPlayers.save(it.erase(player)));
    }

    private void requireReportable(PlayerIdentifier reporter, PlayerIdentifier target) {
        if (target.equals(reporter)) {
            throw notAllowed("A player cannot report themselves");
        }
        if (AccountIdentifier.SYSTEM.id().equals(target.id())) {
            throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:user:protectedAccount", "The system account cannot be moderated");
        }
        if (account(target).getDeletedAt() != null) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:userReport:targetDeleted", "The user has deleted their account");
        }
    }

    private Account account(PlayerIdentifier player) {
        return accounts.findAny(new AccountIdentifier(player.id()))
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:user:notFound", "This account does not exist"));
    }

    private void requireOpponents(GameIdentifier id, PlayerIdentifier reporter, PlayerIdentifier target) {
        Game game = games.find(id)
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:game:notFound", "Cette partie n'existe pas"));
        if (game.getStatus() != GameStatus.FINISHED) {
            throw notAllowed("The game is not finished");
        }
        if (!game.players().contains(reporter) || !game.players().contains(target)) {
            throw notAllowed("The reported player was not the opponent in this game");
        }
    }

    private static Set<ReportStatus> statuses(boolean closed) {
        return closed ? EnumSet.complementOf(EnumSet.of(ReportStatus.OPEN)) : EnumSet.of(ReportStatus.OPEN);
    }

    private static Problem notAllowed(String detail) {
        return new Problem(HttpStatus.FORBIDDEN, "urn:joutio:user:reportNotAllowed", detail);
    }
}
