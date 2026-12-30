package com.joutio.moderation.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.media.service.MediaService;
import com.joutio.moderation.aggregate.BugReport;
import com.joutio.moderation.identifier.BugReportIdentifier;
import com.joutio.moderation.repository.BugReports;
import com.joutio.moderation.service.ReportThrottleService.Sender;
import com.joutio.moderation.valueobject.BugContext;
import com.joutio.moderation.valueobject.BugDescription;
import com.joutio.moderation.valueobject.BugPlatform;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.ConcurrentChange;
import com.joutio.shared.exception.Problem;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.info.BuildProperties;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class BugReportService {

    private static final String FORM = "bug";

    private final BugReports bugs;
    private final MediaService media;
    private final ReportThrottleService throttle;
    private final BuildProperties build;
    private final Clock clock;

    public BugReportIdentifier report(PlayerIdentifier reporter, BugDescription description, BugPlatform platform, @Nullable String appVersion,
                                      @Nullable String clientVersion, @Nullable String device, @Nullable String screenshotUrl) {
        if (screenshotUrl != null) {
            media.requireIssued(screenshotUrl);
        }
        admit(reporter.id().toString());
        BugContext context = new BugContext(platform, appVersion, clientVersion, build.getVersion(), device);
        return bugs.save(new BugReport(reporter, description, context, screenshotUrl, clock.instant())).getId();
    }

    /** Depuis le site, sans compte. Un champ piège rempli vient d'un robot : même réponse, rien n'est enregistré. */
    public BugReportIdentifier receive(BugDescription description, @Nullable String email, @Nullable String device, boolean trapped, String address) {
        BugContext context = new BugContext(BugPlatform.SITE, null, null, build.getVersion(), device);
        BugReport bug = new BugReport(description, context, email, clock.instant());
        if (trapped) {
            return bug.getId();
        }
        admit(address);
        return bugs.save(bug).getId();
    }

    public void close(BugReportIdentifier id, PlayerIdentifier by) {
        bugs.save(bug(id).close(by, clock.instant()));
    }

    @Transactional(readOnly = true)
    public BugReport bug(BugReportIdentifier id) {
        return bugs.findById(id).orElseThrow(BugReport::notFound);
    }

    /** Une page des bugs traités, par date de clôture, ou de ceux qui attendent, par date de réception. */
    @Transactional(readOnly = true)
    public Page<BugReport> page(boolean closed, Sort.Direction direction, int page, int size) {
        PageRequest wanted = PageRequest.of(page, size, Sort.by(direction, closed ? "closedAt" : "receivedAt").and(Sort.by("id.id")));
        return closed ? bugs.findByClosedAtIsNotNull(wanted) : bugs.findByClosedAtIsNull(wanted);
    }

    /** Les bugs qui attendent. */
    @Transactional(readOnly = true)
    public long open() {
        return bugs.countByClosedAtIsNull();
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        bugs.findByReporter(Association.forId(new PlayerIdentifier(event.account().id()))).forEach(bug -> bugs.save(bug.forgetReporter()));
    }

    private void admit(String address) {
        if (!throttle.admits(new Sender(FORM, address))) {
            throw new Problem(HttpStatus.TOO_MANY_REQUESTS, "urn:joutio:bug:tooMany", "Too many bugs reported within the hour. Try again later");
        }
    }
}
