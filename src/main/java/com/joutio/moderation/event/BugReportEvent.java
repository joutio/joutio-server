package com.joutio.moderation.event;

import com.joutio.moderation.identifier.BugReportIdentifier;
import com.joutio.moderation.valueobject.BugPlatform;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à un bug signalé. */
public sealed interface BugReportEvent extends DomainEvent {

    BugReportIdentifier bug();

    record BugReported(BugReportIdentifier bug, BugPlatform platform, String description, Instant receivedAt) implements BugReportEvent {}

    record BugReportClosed(BugReportIdentifier bug, Instant closedAt) implements BugReportEvent {}
}
