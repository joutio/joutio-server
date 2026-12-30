package com.joutio.moderation.aggregate;

import com.joutio.moderation.event.ContentNoticeDecided;
import com.joutio.moderation.event.ContentNoticeReceived;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.valueobject.ContentAddress;
import com.joutio.moderation.valueobject.NoticeCategory;
import com.joutio.moderation.valueobject.NoticeDecision;
import com.joutio.moderation.valueobject.NoticeStatus;
import com.joutio.moderation.valueobject.NotifierQuality;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/**
 * Une notification de contenu illicite (LCEN art. 6-I-5, DSA art. 16), gardée avec sa décision : la preuve de la diligence
 * de Joutio comme hébergeur. La décision s'enregistre ; elle ne retire rien d'elle-même.
 */
@Getter
public class ContentNotice extends AbstractAggregateRoot<ContentNotice> implements AggregateRoot<ContentNotice, ContentNoticeIdentifier> {

    private final ContentNoticeIdentifier id;
    private @Enumerated(EnumType.STRING) NoticeStatus status = NoticeStatus.RECEIVED;
    private final String notifierName;
    private final String notifierEmail;
    private final @Enumerated(EnumType.STRING) NotifierQuality notifierQuality;
    private final String contentUrl;
    /** Le sujet visé ; absent pour toute autre adresse. */
    private final @Nullable Association<Topic, TopicIdentifier> topic;
    private final @Enumerated(EnumType.STRING) NoticeCategory category;
    private final String description;
    private final @Nullable String rightsEvidence;
    private final boolean goodFaith;
    private final @Nullable Association<Player, PlayerIdentifier> reporterUserId;
    private final Instant receivedAt;
    private @Nullable Instant decidedAt;
    private @Nullable Association<Player, PlayerIdentifier> decidedBy;
    private @Nullable @Enumerated(EnumType.STRING) NoticeDecision decision;
    private @Nullable String decisionReason;
    private @Version Long version;

    public ContentNotice(String notifierName, String notifierEmail, NotifierQuality quality, String contentUrl, NoticeCategory category,
                         String description, @Nullable String rightsEvidence, boolean goodFaith, @Nullable PlayerIdentifier reporter,
                         Instant now) {
        if (!goodFaith) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:notice:goodFaithRequired",
                    "Confirm that the information in the notice is accurate (goodFaith=true)");
        }
        this.id = new ContentNoticeIdentifier(UUID.randomUUID());
        this.notifierName = required(notifierName);
        this.notifierEmail = required(notifierEmail);
        this.notifierQuality = quality;
        this.contentUrl = required(contentUrl);
        this.topic = new ContentAddress(this.contentUrl).topic().<Association<Topic, TopicIdentifier>>map(Association::forId).orElse(null);
        this.category = category;
        this.description = required(description);
        this.rightsEvidence = rightsEvidence == null || rightsEvidence.isBlank() ? null : rightsEvidence.strip();
        this.goodFaith = true;
        this.reporterUserId = reporter == null ? null : Association.forId(reporter);
        this.receivedAt = now;
        registerEvent(new ContentNoticeReceived(id, category, this.contentUrl, now));
    }

    /** La décision motivée de la modération ; une nouvelle remplace la précédente. */
    public ContentNotice decide(NoticeDecision decision, String reason, PlayerIdentifier by, Instant now) {
        this.decision = decision;
        this.decisionReason = required(reason);
        this.decidedBy = Association.forId(by);
        this.decidedAt = now;
        this.status = decision == NoticeDecision.REJECTED ? NoticeStatus.REJECTED : NoticeStatus.ACTIONED;
        registerEvent(new ContentNoticeDecided(id, decision, now));
        return this;
    }

    public static Problem invalid() {
        return new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:notice:invalid", "A required field of the notice is missing");
    }

    public static Problem notFound() {
        return new Problem(HttpStatus.NOT_FOUND, "urn:joutio:notice:notFound", "The content notice was not found");
    }

    private static String required(@Nullable String value) {
        if (value == null || value.isBlank()) {
            throw invalid();
        }
        return value.strip();
    }
}
