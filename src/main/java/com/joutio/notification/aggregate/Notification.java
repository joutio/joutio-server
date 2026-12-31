package com.joutio.notification.aggregate;

import com.joutio.chat.valueobject.MessageContent;
import com.joutio.chat.valueobject.MessageContent.EmoteMessage;
import com.joutio.chat.valueobject.MessageContent.QuickReplyMessage;
import com.joutio.chat.valueobject.QuickReply;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.notification.event.NotificationEvent.NotificationCreated;
import com.joutio.notification.event.NotificationEvent.NotificationDeleted;
import com.joutio.notification.event.NotificationEvent.NotificationRead;
import com.joutio.notification.event.NotificationEvent.NotificationRoomClosed;
import com.joutio.notification.identifier.NotificationIdentifier;
import com.joutio.notification.problem.NotificationProblem.AnonymousActor;
import com.joutio.notification.problem.NotificationProblem.NotRecipient;
import com.joutio.notification.valueobject.NotificationType;
import com.joutio.notification.valueobject.TopicUnpublishReason;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.valueobject.Pseudonym;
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

/**
 * Une ligne de la boîte d'un joueur. Seul son destinataire la lit et la supprime ; un signalement n'a jamais d'auteur. Le même
 * événement n'en écrit qu'une : type, origine, destinataire et instant de l'événement sont uniques.
 */
@Getter
public class Notification extends AbstractAggregateRoot<Notification> implements AggregateRoot<Notification, NotificationIdentifier> {

    private final NotificationIdentifier id;
    private final Association<Player, PlayerIdentifier> recipient;
    private final @Enumerated(EnumType.STRING) NotificationType type;
    /** Le défi, le salon, le fil de discussion, le signalement, le suiveur, la suspension, le sujet ou le contenu signalé à l'origine. */
    private final UUID source;
    private final Instant occurredAt;
    private final Instant createdAt;
    private @Nullable Association<Player, PlayerIdentifier> actor;
    private @Nullable Pseudonym pseudonym;
    private @Nullable Association<Topic, TopicIdentifier> topic;
    /** La partie d'origine d'une revanche, ou celle dont on parle. */
    private @Nullable Association<Game, GameIdentifier> game;
    /** Le salon d'un défi accepté ou d'un message, tant qu'il attend ses joueurs. */
    private @Nullable Association<Room, RoomIdentifier> room;
    private @Nullable @Enumerated(EnumType.STRING) TopicUnpublishReason reason;
    /** Ce que dit un message : l'un ou l'autre. */
    private @Nullable @Enumerated(EnumType.STRING) Cosmetic emote;
    private @Nullable @Enumerated(EnumType.STRING) QuickReply quickReply;
    /** Elle remplace une ligne pas encore lue : le téléphone a déjà sonné. */
    private boolean quiet;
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
            throw new AnonymousActor();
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

    public Notification resultOf(GameIdentifier game) {
        this.game = Association.forId(game);
        return this;
    }

    public Notification saying(MessageContent content) {
        switch (content) {
            case EmoteMessage(Cosmetic sent) -> emote = sent;
            case QuickReplyMessage(QuickReply sent) -> quickReply = sent;
        }
        return this;
    }

    public Notification quietly() {
        quiet = true;
        return this;
    }

    /** Part aussi sur le téléphone. */
    public boolean pushed() {
        return type.pushed() && !quiet;
    }

    public Notification opening(RoomIdentifier room) {
        this.room = Association.forId(room);
        return this;
    }

    /** Partie lancée, salon annulé ou expiré : la ligne reste, elle n'ouvre plus rien. */
    public Notification closeRoom() {
        if (room != null) {
            room = null;
            registerEvent(new NotificationRoomClosed(id, recipient.getId()));
        }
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
            throw new NotRecipient();
        }
    }
}
