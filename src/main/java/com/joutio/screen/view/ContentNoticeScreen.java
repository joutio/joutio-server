package com.joutio.screen.view;

import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.valueobject.NoticeCategory;
import com.joutio.moderation.valueobject.NoticeDecision;
import com.joutio.moderation.valueobject.NotifierQuality;
import java.time.Instant;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Un contenu notifié : ce qu'il vise, ce qui est reproché, qui le notifie et la décision. {@code reporter} : le compte du notifiant, s'il en a un. */
public record ContentNoticeScreen(ContentNoticeIdentifier noticeId, NoticeCategory category, @Nullable TopicItem topic, String contentUrl,
                                  String description, @Nullable String rightsEvidence, String notifierName, String notifierEmail,
                                  NotifierQuality notifierQuality, @Nullable PlayerCard reporter, Instant receivedAt,
                                  @Nullable NoticeDecision decision, @Nullable String decisionReason, @Nullable Instant decidedAt,
                                  Set<ContentNoticeAction> actions) {}
