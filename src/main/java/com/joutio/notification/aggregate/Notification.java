package com.joutio.notification.aggregate;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.notification.event.NotificationEvent.NotificationCreated;
import com.joutio.notification.event.NotificationEvent.NotificationDeleted;
import com.joutio.notification.event.NotificationEvent.NotificationRead;
import com.joutio.notification.identifier.NotificationIdentifier;
import com.joutio.notification.valueobject.NotificationType;
import com.joutio.notification.valueobject.TopicUnpublishReason;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.valueobject.Pseudonym;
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
 * Une ligne de la boîte d'un joueur. Seul son destinataire la lit et la supprime ; un signalement n'a jamais d'auteur. Le même
 * événement n'en écrit qu'une : type, origine, destinataire et instant de l'événement sont uniques.
 */
@Getter
public class Notification extends AbstractAggregateRoot<Notification> implements AggregateRoot<Notification, NotificationIdentifier> {

    private final NotificationIdentifier id;
    private final Association<Player, PlayerIdentifier> recipient;
    private final @Enumerated(EnumType.STRING) NotificationType type;
    /** Le défi, le salon, le signalement, le suiveur, la suspension, le sujet ou le contenu signalé à l'origine. */
    private final UUID source;
    private final Instant occurredAt;
    private final Instant createdAt;
    private @Nullable Association<Player, PlayerIdentifier> actor;
    private @Nullable Pseudonym pseudonym;
    private @Nullable Association<Topic, TopicIdentifier> topic;
    /** La partie d'origine d'une revanche. */
    private @Nullable Association<Game, GameIdentifier> game;
    private @Nullable @Enumerated(EnumType.STRING) TopicUnpublishReason reason;
    private @Nullable Instant expiresAt;
    private @Nullable Instant readAt;
    private @Version Long version;

    public Notification(PlayerIdentifier recipient, NotificationType type, UUID source, Instant occurredAt, Instant now) {
        this.id = new NotificationIdentifier(UUID.randomUUID());
        this.recipient = Association.forId(recipient);
        this.type = type;
        this.source = source;
        this.occurredAt = occurredAt;
        this.createdAt = now;
        registerEvent(new NotificationCreated(id, recipient));
    }

    /** L'auteur et son pseudonyme à l'écriture. */
    public Notification by(PlayerIdentifier actor, @Nullable Pseudonym pseudonym) {
        if (type.anonymous()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:notification:anonymousActor", "This notification type never keeps its actor");
        }
        this.actor = Association.forId(actor);
        this.pseudonym = pseudonym;
        return this;
    }

    public Notification about(TopicIdentifier topic) {
        this.topic = Association.forId(topic);
        return this;
    }

    public Notification rematchOf(@Nullable GameIdentifier game) {
        this.game = game == null ? null : Association.forId(game);
        return this;
    }

    public Notification because(TopicUnpublishReason reason) {
        this.reason = reason;
        return this;
    }

    public Notification until(Instant expiresAt) {
        this.expiresAt = expiresAt;
        return this;
    }

    public Notification read(PlayerIdentifier player, Instant now) {
        requireRecipient(player);
        if (readAt == null) {
            readAt = now;
            registerEvent(new NotificationRead(id, recipient.getId()));
        }
        return this;
    }

    public Notification delete() {
        registerEvent(new NotificationDeleted(id, recipient.getId()));
        return this;
    }

    public void requireRecipient(PlayerIdentifier player) {
        if (!recipient.pointsTo(player)) {
            throw new Problem(HttpStatus.FORBIDDEN, "urn:joutio:notification:notRecipient", "Only the recipient can change this notification");
        }
    }
}
