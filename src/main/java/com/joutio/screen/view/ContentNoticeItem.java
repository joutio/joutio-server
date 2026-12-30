package com.joutio.screen.view;

import com.joutio.moderation.aggregate.ContentNotice;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.valueobject.NoticeCategory;
import com.joutio.moderation.valueobject.NoticeDecision;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Un contenu notifié dans la liste du staff. {@code topic} : le sujet visé, absent s'il est supprimé ou si l'adresse est autre. */
public record ContentNoticeItem(ContentNoticeIdentifier noticeId, NoticeCategory category, @Nullable TopicItem topic, String contentUrl,
                                String notifierName, Instant receivedAt, @Nullable NoticeDecision decision, @Nullable Instant decidedAt) {

    public static ContentNoticeItem of(ContentNotice notice, @Nullable TopicItem topic) {
        return new ContentNoticeItem(notice.getId(), notice.getCategory(), topic, notice.getContentUrl(), notice.getNotifierName(),
                notice.getReceivedAt(), notice.getDecision(), notice.getDecidedAt());
    }
}
