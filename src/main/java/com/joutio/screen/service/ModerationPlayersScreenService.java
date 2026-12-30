package com.joutio.screen.service;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.entity.Premium;
import com.joutio.identity.entity.Suspension;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.AccountFilter;
import com.joutio.identity.valueobject.AccountReports;
import com.joutio.identity.valueobject.AccountStatus;
import com.joutio.moderation.aggregate.ReportedPlayer;
import com.joutio.moderation.entity.PlayerReport;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.identifier.ReportedPlayerIdentifier;
import com.joutio.moderation.service.PlayerReportService;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.AdminProfileItem;
import com.joutio.screen.view.AdminUser;
import com.joutio.screen.view.AdminUserReportItem;
import com.joutio.screen.view.AdminUserRow;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.StaffPlayerAction;
import com.joutio.screen.view.StaffPlayerReportsScreen;
import com.joutio.screen.view.StaffPlayerScreen;
import com.joutio.screen.view.StaffPlayerSort;
import com.joutio.screen.view.UserPremium;
import com.joutio.screen.view.UserReport;
import com.joutio.screen.view.UserSuspension;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.SearchResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

/** Modération › Joueurs : tous les joueurs, le dossier de l'un d'eux et ses signalements. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ModerationPlayersScreenService {

    /** Le nombre de joueurs qu'une recherche par pseudonyme retient. */
    private static final int PSEUDONYM_MATCHES = 100;

    /** Les signalements ouverts que montre le dossier. */
    private static final int LATEST_REPORTS = 3;

    private final AccountService accounts;
    private final PlayerService players;
    private final PlayerReportService reports;
    private final PlayerCardService cards;
    private final Clock clock;

    /** Tout se cumule. Un motif se cherche parmi les signalements que {@code state} retient. Un compte supprimé n'y est pas. */
    public SearchResponse<AdminUserRow> players(@Nullable String text, @Nullable AccountReports state, Set<PlayerReportReason> reasons,
                                                @Nullable AccountStatus status, boolean premium, boolean staff, StaffPlayerSort sort, int page, int size) {
        Set<AccountIdentifier> named = text == null || text.isBlank() ? Set.of() : accounts(players.named(text, PSEUDONYM_MATCHES));
        Set<AccountIdentifier> among = reasons.isEmpty() ? null : accounts(reports.reportedFor(reasons, state == AccountReports.OPEN));
        Set<AccountStatus> statuses = status == null ? Set.of(AccountStatus.ACTIVE, AccountStatus.SUSPENDED) : Set.of(status);
        Page<Account> found = accounts.search(new AccountFilter(text, named, among, statuses, state, premium, staff), PageRequest.of(page, size, order(sort)));
        Map<PlayerIdentifier, PlayerCard> shown = cards.of(found.map(it -> new PlayerIdentifier(it.getId().id())).toList());
        Instant now = clock.instant();
        return SearchResponse.of(found, account ->
                new AdminUserRow(AdminUser.of(account, now), shown.get(new PlayerIdentifier(account.getId().id()))));
    }

    /** Un signalement effacé, avec son auteur ou sa cible, n'existe plus. */
    public StaffPlayerScreen reported(PlayerIdentifier me, PlayerReportIdentifier report) {
        return player(me, reports.target(report).orElseThrow(ReportedPlayer::reportNotFound));
    }

    public StaffPlayerScreen player(PlayerIdentifier me, PlayerIdentifier id) {
        Account account = accounts.findAny(new AccountIdentifier(id.id()))
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:user:notFound", "This account does not exist"));
        Instant now = clock.instant();
        Page<PlayerReport> latest = reports.reports(id, false, null, PageRequest.of(0, LATEST_REPORTS));
        return new StaffPlayerScreen(AdminUser.of(account, now),
                account.suspension(now).map(UserSuspension::of).orElse(null),
                account.getPremiums().stream().filter(it -> it.active(now)).findFirst().map(UserPremium::of).orElse(null),
                players.find(id).map(player -> AdminProfileItem.of(player, cards.of(Set.of(id)).get(id))).orElse(null),
                account.getSuspensions().stream().sorted(Comparator.comparing(Suspension::getSince).reversed()).map(UserSuspension::of).toList(),
                account.getPremiums().stream().sorted(Comparator.comparing(Premium::getGrantedAt).reversed()).map(UserPremium::of).toList(),
                (int) latest.getTotalElements(),
                reports.count(id, true),
                reports.reasons(id, false),
                items(id, latest).getContent(),
                actions(account, new AccountIdentifier(me.id()), latest.getTotalElements() > 0, now));
    }

    /**
     * Le compte système et un compte supprimé ne se suspendent pas et ne reçoivent pas Premium. Personne ne se suspend soi-même,
     * et un compte du staff ne s'efface pas d'ici.
     */
    private static Set<StaffPlayerAction> actions(Account account, AccountIdentifier me, boolean open, Instant now) {
        Set<StaffPlayerAction> actions = EnumSet.noneOf(StaffPlayerAction.class);
        if (account.status(now) == AccountStatus.SUSPENDED) {
            actions.add(StaffPlayerAction.REINSTATE);
        } else if (account.status(now) == AccountStatus.ACTIVE && !account.getId().equals(AccountIdentifier.SYSTEM) && !account.getId().equals(me)) {
            actions.add(StaffPlayerAction.SUSPEND);
        }
        if (account.getPremiums().stream().anyMatch(it -> it.active(now))) {
            actions.add(StaffPlayerAction.REVOKE_PREMIUM);
        } else if (account.status(now) != AccountStatus.DELETED && !account.getId().equals(AccountIdentifier.SYSTEM)) {
            actions.add(StaffPlayerAction.GRANT_PREMIUM);
        }
        if (open) {
            actions.add(StaffPlayerAction.CLOSE_REPORTS);
        }
        if (account.status(now) != AccountStatus.DELETED && !account.isStaff()) {
            actions.add(StaffPlayerAction.DELETE);
        }
        return actions;
    }

    public StaffPlayerReportsScreen reports(PlayerIdentifier id, boolean closed, @Nullable PlayerReportReason reason, Pageable page) {
        return new StaffPlayerReportsScreen(reports.count(id, closed), reports.reasons(id, closed),
                SearchResponse.of(items(id, reports.reports(id, closed, reason, page)), item -> item));
    }

    /** Chaque signalement avec la carte de son auteur. */
    private Page<AdminUserReportItem> items(PlayerIdentifier id, Page<PlayerReport> found) {
        Optional<ReportedPlayerIdentifier> thread = reports.thread(id);
        Map<PlayerIdentifier, PlayerCard> reporters = cards.of(found.stream().map(it -> it.getReporter().getId()).distinct().toList());
        return found.map(report -> new AdminUserReportItem(UserReport.of(thread.orElseThrow(), id, report), reporters.get(report.getReporter().getId())));
    }

    private static Sort order(StaffPlayerSort sort) {
        Sort registered = Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id.id"));
        Sort reported = Sort.by(Sort.Order.desc("lastReportedAt").nullsLast()).and(registered);
        return switch (sort) {
            case RECENT -> registered;
            case RECENT_REPORT -> reported;
            case MOST_REPORTS -> Sort.by(Sort.Direction.DESC, "openReports", "totalReports").and(reported);
        };
    }

    private static Set<AccountIdentifier> accounts(Collection<PlayerIdentifier> players) {
        return players.stream().map(it -> new AccountIdentifier(it.id())).collect(Collectors.toSet());
    }
}
