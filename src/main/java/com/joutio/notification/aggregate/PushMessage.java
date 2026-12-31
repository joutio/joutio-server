package com.joutio.notification.aggregate;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.notification.identifier.PushMessageIdentifier;
import com.joutio.notification.valueobject.NotificationType;
import com.joutio.notification.valueobject.PushMessageRules;
import com.joutio.notification.valueobject.PushOutcome;
import com.joutio.notification.valueobject.PushStatus;
import com.joutio.notification.valueobject.PushToken;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Version;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/**
 * Une notification à livrer sur un téléphone : envoyée, puis son reçu lu 15 minutes plus tard. Chaque étape a cinq essais, à 5 s
 * puis le double. Pris par un passage et jamais rendu, il redevient dû à la fin de la prise.
 */
@Getter
public class PushMessage extends AbstractAggregateRoot<PushMessage> implements AggregateRoot<PushMessage, PushMessageIdentifier> {

    private final PushMessageIdentifier id;
    private final Association<Notification, com.joutio.notification.identifier.NotificationIdentifier> notification;
    private final Association<Player, PlayerIdentifier> recipient;
    private final Association<PushDevice, com.joutio.notification.identifier.PushDeviceIdentifier> device;
    private final PushToken token;
    private final @Enumerated(EnumType.STRING) NotificationType type;
    private final UUID source;
    private final @Nullable Association<Game, GameIdentifier> game;
    private final @Nullable Association<Room, RoomIdentifier> room;
    private final Instant expiresAt;
    private final Instant createdAt;
    private @Enumerated(EnumType.STRING) PushStatus status = PushStatus.PENDING;
    private @Nullable String ticket;
    private int attempts;
    private Instant dueAt;
    private @Version Long version;

    public PushMessage(Notification notification, PushDevice device, Instant now) {
        this.id = new PushMessageIdentifier(UUID.randomUUID());
        this.notification = Association.forId(notification.getId());
        this.recipient = notification.getRecipient();
        this.device = Association.forId(device.getId());
        this.token = device.getToken();
        this.type = notification.getType();
        this.source = notification.getSource();
        this.game = notification.getGame();
        this.room = notification.getRoom();
        this.expiresAt = PushMessageRules.STANDARD.expiresAt(notification.getExpiresAt(), now);
        this.createdAt = now;
        this.dueAt = now;
    }

    /** Le prend pour ce passage : aucun autre ne le voit avant la fin de la prise. Au-delà des essais permis, il est abandonné. */
    public PushMessage take(Duration lease, Instant now) {
        attempts++;
        dueAt = now.plus(lease);
        if (attempts > PushMessageRules.STANDARD.attempts()) {
            abandon();
        }
        return this;
    }

    public PushMessage abandon() {
        status = PushStatus.FAILED;
        return this;
    }

    public PushMessage record(PushOutcome outcome, Instant now) {
        switch (outcome.result()) {
            case ACCEPTED -> {
                status = PushStatus.SENT;
                ticket = outcome.ticket();
                attempts = 0;
                dueAt = PushMessageRules.STANDARD.receiptAt(now);
            }
            case DELIVERED -> status = PushStatus.DELIVERED;
            case RETRY -> retry(now);
            case INVALID_TOKEN, REJECTED -> abandon();
        }
        return this;
    }

    public boolean due() {
        return status == PushStatus.PENDING || status == PushStatus.SENT;
    }

    private void retry(Instant now) {
        boolean expiredBeforeSending = status == PushStatus.PENDING && !now.isBefore(expiresAt);
        if (attempts >= PushMessageRules.STANDARD.attempts() || expiredBeforeSending) {
            abandon();
            return;
        }
        dueAt = PushMessageRules.STANDARD.retryAt(attempts, now);
    }
}
