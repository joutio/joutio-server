package com.joutio.notification.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.notification.aggregate.PushDevice;
import com.joutio.notification.aggregate.PushMessage;
import com.joutio.notification.configuration.PushProperties;
import com.joutio.notification.event.NotificationEvent.NotificationCreated;
import com.joutio.notification.identifier.PushMessageIdentifier;
import com.joutio.notification.repository.Notifications;
import com.joutio.notification.repository.PushMessages;
import com.joutio.notification.valueobject.PushOutcome;
import com.joutio.notification.valueobject.PushStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.data.domain.Limit;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.modulith.moments.DayHasPassed;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

/** La file d'envoi sur mobile : remplie avec la notification, vidée par {@link ExpoService}. */
@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class PushMessageService {

    private static final Duration KEPT = Duration.ofDays(7);

    private final PushMessages messages;
    private final Notifications notifications;
    private final PushDeviceService devices;
    private final NotificationPreferencesService preferences;
    private final PushProperties properties;
    private final Clock clock;

    /** Les messages dus, pris pour la durée donnée. Ceux qui n'ont plus lieu de partir sont abandonnés ici. */
    public List<PushMessage> take(int count, Duration lease) {
        Instant now = clock.instant();
        return messages.findByStatusInAndDueAtLessThanEqualOrderByDueAt(List.of(PushStatus.PENDING, PushStatus.SENT), now, Limit.of(count))
                .stream()
                .map(message -> {
                    message.take(lease, now);
                    // Le reçu d'un envoi accepté se lit même après l'échéance.
                    if (message.getStatus() == PushStatus.PENDING && !stillWanted(message, now)) {
                        message.abandon();
                    }
                    return messages.save(message);
                })
                .filter(PushMessage::due)
                .toList();
    }

    public void record(PushMessageIdentifier id, PushOutcome outcome) {
        messages.findById(id).ifPresent(message -> {
            messages.save(message.record(outcome, clock.instant()));
            if (outcome.result() == PushOutcome.Result.INVALID_TOKEN) {
                devices.forget(message.getDevice().getId(), message.getToken());
            }
        });
    }

    /** Dans la transaction de la notification : une par téléphone du destinataire. */
    @DomainEventHandler
    void on(NotificationCreated event) {
        if (!properties.enabled()) {
            return;
        }
        notifications.findById(event.notification())
                .filter(it -> it.getType().pushed())
                .ifPresent(notification -> devices.of(event.recipient())
                        .forEach(device -> messages.save(new PushMessage(notification, device, clock.instant()))));
    }

    @DomainEventHandler
    void on(DayHasPassed day) {
        messages.deleteByCreatedAtBefore(clock.instant().minus(KEPT));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        messages.deleteByRecipient(Association.forId(new PlayerIdentifier(event.account().id())));
    }

    /** Pas échu, le même jeton toujours inscrit, la notification toujours là, sa catégorie toujours active. */
    private boolean stillWanted(PushMessage message, Instant now) {
        boolean sameDevice = devices.find(message.getDevice().getId()).map(PushDevice::getToken).filter(message.getToken()::equals).isPresent();
        boolean notExpired = now.isBefore(message.getExpiresAt()) && notifications.findById(message.getNotification().getId()).isPresent();
        return sameDevice && notExpired && preferences.enabled(message.getRecipient().getId(),
                message.getType().category(message.getGame() != null));
    }
}
