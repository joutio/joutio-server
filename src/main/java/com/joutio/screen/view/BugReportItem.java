package com.joutio.screen.view;

import com.joutio.moderation.aggregate.BugReport;
import com.joutio.moderation.identifier.BugReportIdentifier;
import com.joutio.moderation.valueobject.BugPlatform;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Un bug dans la liste du staff. {@code appVersion} est absente depuis le site. */
public record BugReportItem(BugReportIdentifier bugId, String description, BugPlatform platform, @Nullable String appVersion, boolean screenshot,
                            Instant receivedAt, @Nullable Instant closedAt) {

    public static BugReportItem of(BugReport bug) {
        return new BugReportItem(bug.getId(), bug.getDescription().description(), bug.getContext().platform(), bug.getContext().appVersion(),
                bug.getScreenshotUrl() != null, bug.getReceivedAt(), bug.getClosedAt());
    }
}
