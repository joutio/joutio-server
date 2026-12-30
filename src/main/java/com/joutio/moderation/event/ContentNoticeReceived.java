package com.joutio.moderation.event;

import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.valueobject.NoticeCategory;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;

/** Un contenu illicite est signalé par le formulaire. */
public record ContentNoticeReceived(ContentNoticeIdentifier notice, NoticeCategory category, String contentUrl, Instant receivedAt)
        implements DomainEvent {}
