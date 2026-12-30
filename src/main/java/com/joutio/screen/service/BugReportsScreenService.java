package com.joutio.screen.service;

import com.joutio.moderation.aggregate.BugReport;
import com.joutio.moderation.identifier.BugReportIdentifier;
import com.joutio.moderation.service.BugReportService;
import com.joutio.moderation.valueobject.BugContext;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.view.BugReportAction;
import com.joutio.screen.view.BugReportItem;
import com.joutio.screen.view.BugReportScreen;
import com.joutio.screen.view.BugReportsScreen;
import com.joutio.screen.view.ModerationSort;
import com.joutio.shared.valueobject.SearchResponse;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/** Modération › Bugs : ceux qui attendent, ceux qui sont traités, et le détail de l'un d'eux. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class BugReportsScreenService {

    private final BugReportService bugs;
    private final PlayerCardService cards;

    public BugReportsScreen bugs(boolean closed, ModerationSort sort, int page, int size) {
        return new BugReportsScreen(bugs.open(), SearchResponse.of(
                bugs.page(closed, sort == ModerationSort.RECENT ? Sort.Direction.DESC : Sort.Direction.ASC, page, size), BugReportItem::of));
    }

    public BugReportScreen bug(BugReportIdentifier id) {
        BugReport bug = bugs.bug(id);
        BugContext context = bug.getContext();
        PlayerIdentifier reporter = bug.getReporter() == null ? null : bug.getReporter().getId();
        return new BugReportScreen(bug.getId(), bug.getDescription().description(), bug.getScreenshotUrl(), context.platform(), context.appVersion(),
                context.clientVersion(), context.serverVersion(), context.device(),
                reporter == null ? null : cards.of(Set.of(reporter)).get(reporter), bug.getEmail(), bug.getReceivedAt(), bug.getClosedAt(),
                bug.open() ? Set.of(BugReportAction.CLOSE) : Set.of());
    }
}
