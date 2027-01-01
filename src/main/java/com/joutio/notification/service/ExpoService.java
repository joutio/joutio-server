package com.joutio.notification.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.joutio.notification.aggregate.PushMessage;
import com.joutio.notification.configuration.PushProperties;
import com.joutio.notification.identifier.PushMessageIdentifier;
import com.joutio.notification.valueobject.NotificationType;
import com.joutio.notification.valueobject.PushOutcome;
import com.joutio.notification.valueobject.PushOutcome.Result;
import com.joutio.notification.valueobject.PushStatus;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.modulith.moments.SecondHasPassed;
import org.springframework.scheduling.annotation.Async;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * L'envoi par Expo : toutes les 2 s, les messages dus sont pris, envoyés ou leur reçu lu, puis notés. Les appels sont hors de
 * toute transaction, groupés en une requête d'envoi et une de reçus.
 */
@Slf4j
@Service
class ExpoService {

    private static final int BATCH = 50;
    private static final Duration LEASE = Duration.ofSeconds(60);
    private static final long MAX_TIME_TO_LIVE_SECONDS = 3600;

    private final PushMessageService messages;
    private final PushProperties properties;
    private final Clock clock;
    private final RestClient expo;

    ExpoService(PushMessageService messages, PushProperties properties, Clock clock, RestClient.Builder http) {
        this.messages = messages;
        this.properties = properties;
        this.clock = clock;
        this.expo = http.baseUrl(properties.baseUrl()).build();
    }

    /** Ce que l'app lit pour router le toucher sur la notification. */
    record PushData(String notificationId, String userId, String type, String sourceId, @Nullable String gameId, @Nullable String roomId, String expiresAt) {}

    record Message(String to, String title, String body, String sound, String priority, String channelId, long ttl, PushData data) {}

    record ReceiptRequest(List<String> ids) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Details(@Nullable String error) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Ticket(@Nullable String status, @Nullable String id, @Nullable Details details) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SendResponse(@Nullable List<Ticket> data) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ReceiptResponse(@Nullable Map<String, Ticket> data) {}

    @Async
    @DomainEventHandler
    void on(SecondHasPassed event) {
        if (event.getTime().getSecond() % 2 == 0 && properties.enabled()) {
            deliver();
        }
    }

    void deliver() {
        List<PushMessage> due = messages.take(BATCH, LEASE);
        send(due.stream().filter(it -> it.getStatus() == PushStatus.PENDING).toList()).forEach(messages::record);
        receipts(due.stream().filter(it -> it.getStatus() == PushStatus.SENT).toList()).forEach(messages::record);
    }

    private Map<PushMessageIdentifier, PushOutcome> send(List<PushMessage> due) {
        if (due.isEmpty()) {
            return Map.of();
        }
        try {
            SendResponse response = post("/send", due.stream().map(this::message).toList(), SendResponse.class);
            List<Ticket> tickets = response == null ? null : response.data();
            Map<PushMessageIdentifier, PushOutcome> outcomes = new HashMap<>();
            for (int i = 0; i < due.size(); i++) {
                outcomes.put(due.get(i).getId(), tickets == null || i >= tickets.size() ? PushOutcome.of(Result.RETRY) : sent(tickets.get(i)));
            }
            return outcomes;
        } catch (RestClientException failure) {
            return failed(due, failure);
        }
    }

    private Map<PushMessageIdentifier, PushOutcome> receipts(List<PushMessage> due) {
        if (due.isEmpty()) {
            return Map.of();
        }
        try {
            ReceiptResponse response = post("/getReceipts", new ReceiptRequest(due.stream().map(PushMessage::getTicket).toList()), ReceiptResponse.class);
            Map<String, Ticket> receipts = response == null || response.data() == null ? Map.of() : response.data();
            Map<PushMessageIdentifier, PushOutcome> outcomes = new HashMap<>();
            due.forEach(message -> outcomes.put(message.getId(), received(receipts.get(message.getTicket()))));
            return outcomes;
        } catch (RestClientException failure) {
            return failed(due, failure);
        }
    }

    private <T> @Nullable T post(String path, Object body, Class<T> answer) {
        return expo.post()
                .uri(path)
                .headers(headers -> {
                    if (StringUtils.hasText(properties.accessToken())) {
                        headers.set(HttpHeaders.AUTHORIZATION, "Bearer " + properties.accessToken());
                    }
                })
                .body(body)
                .retrieve()
                .body(answer);
    }

    private Message message(PushMessage message) {
        long secondsLeft = Duration.between(clock.instant(), message.getExpiresAt()).toSeconds();
        return new Message(
                message.getToken().token(),
                "Joutio",
                text(message),
                "default",
                "high",
                "challenges",
                Math.clamp(secondsLeft, 1, MAX_TIME_TO_LIVE_SECONDS),
                new PushData(
                        message.getNotification().getId().id().toString(),
                        message.getRecipient().getId().id().toString(),
                        message.getType().name(),
                        message.getSource().toString(),
                        message.getGame() == null ? null : message.getGame().getId().id().toString(),
                        message.getRoom() == null ? null : message.getRoom().getId().id().toString(),
                        message.getExpiresAt().toString()));
    }

    private static String text(PushMessage message) {
        if (message.getType() == NotificationType.TOPIC_MEMBER_ADDED) {
            return "Tu as été ajouté à l'équipe d'un sujet.";
        }
        if (message.getType() == NotificationType.WIZZ) {
            return "Ton adversaire t'attend dans le salon.";
        }
        if (message.getType() == NotificationType.OPPONENT_WAITING) {
            return "Un adversaire t'attend. Reviens jouer !";
        }
        if (message.getType() == NotificationType.CHAT_MESSAGE) {
            return "Ton adversaire t'a envoyé un message.";
        }
        if (message.getType() == NotificationType.PLAYER_REGISTERED) {
            return "Un nouveau joueur vient de s'inscrire.";
        }
        return message.getGame() == null ? "Tu as reçu un nouveau défi." : "Ton adversaire te propose une revanche.";
    }

    private static PushOutcome sent(Ticket ticket) {
        return "ok".equals(ticket.status()) && ticket.id() != null ? PushOutcome.accepted(ticket.id()) : refused(ticket);
    }

    private static PushOutcome received(@Nullable Ticket receipt) {
        if (receipt == null) {
            return PushOutcome.of(Result.RETRY);
        }
        return "ok".equals(receipt.status()) ? PushOutcome.of(Result.DELIVERED) : refused(receipt);
    }

    private static PushOutcome refused(Ticket ticket) {
        String error = ticket.details() == null || ticket.details().error() == null ? "unknown" : ticket.details().error();
        log.warn("Expo push refused ({})", error);
        return PushOutcome.of(switch (error) {
            case "DeviceNotRegistered" -> Result.INVALID_TOKEN;
            case "MessageRateExceeded" -> Result.RETRY;
            default -> Result.REJECTED;
        });
    }

    /** Sans réponse, à 429 ou à 5xx, la demande se rejoue ; tout autre statut est un refus. */
    private static Map<PushMessageIdentifier, PushOutcome> failed(List<PushMessage> due, RestClientException failure) {
        Result result = Result.RETRY;
        if (failure instanceof RestClientResponseException response) {
            HttpStatusCode status = response.getStatusCode();
            if (status.value() != 429 && !status.is5xxServerError()) {
                result = Result.REJECTED;
            }
        }
        log.warn("Expo push call failed ({})", failure.getClass().getSimpleName());
        Map<PushMessageIdentifier, PushOutcome> outcomes = new HashMap<>();
        PushOutcome outcome = PushOutcome.of(result);
        due.forEach(message -> outcomes.put(message.getId(), outcome));
        return outcomes;
    }
}
