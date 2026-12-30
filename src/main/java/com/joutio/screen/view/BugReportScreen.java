package com.joutio.screen.view;

import com.joutio.moderation.identifier.BugReportIdentifier;
import com.joutio.moderation.valueobject.BugPlatform;
import java.time.Instant;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Un bug signalé et de quoi le reproduire. {@code reporter} : le joueur, absent depuis le site ou une fois son compte supprimé. */
public record BugReportScreen(BugReportIdentifier bugId, String description, @Nullable String screenshotUrl, BugPlatform platform,
                              @Nullable String appVersion, @Nullable String clientVersion, String serverVersion,
                              @Nullable String device, @Nullable PlayerCard reporter, @Nullable String email, Instant receivedAt,
                              @Nullable Instant closedAt, Set<BugReportAction> actions) {}
