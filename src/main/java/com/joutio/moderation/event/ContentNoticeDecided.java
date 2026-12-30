package com.joutio.moderation.event;

import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.valueobject.NoticeDecision;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;

/** Le staff a rendu sa décision sur un contenu notifié, ou l'a changée. */
public record ContentNoticeDecided(ContentNoticeIdentifier notice, NoticeDecision decision, Instant decidedAt) implements DomainEvent {}
