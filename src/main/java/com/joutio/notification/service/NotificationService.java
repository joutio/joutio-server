package com.joutio.notification.service;

import com.joutio.chat.event.ChatEvent.ChatRead;
import com.joutio.chat.event.ChatEvent.MessageSent;
import com.joutio.chat.service.ChatService;
import com.joutio.game.event.GameResultEvent.ResultEntered;
import com.joutio.game.service.GameResultService;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountRegistered;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.identity.service.AccountService;
import com.joutio.moderation.event.ContentNoticeReceived;
import com.joutio.moderation.event.PlayerReportEvent.PlayerReported;
import com.joutio.player.aggregate.Player;
import com.joutio.shared.exception.ConcurrentChange;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.shared.valueobject.Language;
import java.util.Objects;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeAccepted;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeCancelled;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeDeclined;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeExpired;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeIssued;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeReminded;
import com.joutio.matchmaking.event.QuickMatchEvent.QuickMatchAvailabilityChanged;
import com.joutio.matchmaking.event.QuickMatchEvent.QuickMatchCalled;
import com.joutio.matchmaking.event.QuickMatchEvent.QuickMatchClosed;
import com.joutio.matchmaking.event.RoomEvent.RoomCancelled;
import com.joutio.matchmaking.event.RoomEvent.RoomCompleted;
import com.joutio.matchmaking.event.RoomEvent.RoomEntered;
import com.joutio.matchmaking.event.RoomEvent.RoomExpired;
import com.joutio.matchmaking.event.RoomEvent.RoomFailed;
import com.joutio.matchmaking.event.RoomEvent.RoomReminded;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.ChallengeService;
import com.joutio.matchmaking.service.QuickMatchService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.matchmaking.valueobject.Availability;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReported;
import com.joutio.notification.aggregate.Notification;
import com.joutio.notification.identifier.NotificationIdentifier;
import com.joutio.notification.repository.Notifications;
import com.joutio.notification.valueobject.NotificationType;
import com.joutio.notification.valueobject.TopicUnpublishReason;
import com.joutio.player.event.FollowEvent.PlayerFollowed;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.topic.event.TopicEvent.TopicMemberAdded;
import com.joutio.topic.event.TopicEvent.TopicMemberRemoved;
import com.joutio.topic.event.TopicEvent.TopicUnpublished;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.modulith.events.ApplicationModuleListener;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

/** La boîte : ce qui l'écrit, les autres modules, et ce que son destinataire en fait. Une notification absente n'est pas une erreur. */
@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class NotificationService {

    private final Notifications notifications;
    private final NotificationPreferencesService preferences;
    private final PlayerService players;
    private final TopicService topics;
    private final ChallengeService challenges;
    private final RoomService rooms;
    private final QuickMatchService quickMatches;
    private final GameResultService results;
    private final ChatService chats;
    private final AccountService accounts;
    private final Clock clock;

    public void read(NotificationIdentifier id, PlayerIdentifier me) {
        notifications.findById(id).ifPresent(it -> notifications.save(it.read(me, clock.instant())));
    }

    public void readAll(PlayerIdentifier me) {
        notifications.findByRecipientAndReadAtIsNull(Association.forId(me))
                .forEach(it -> notifications.save(it.read(me, clock.instant())));
    }

    public void delete(NotificationIdentifier id, PlayerIdentifier me) {
        notifications.findById(id).ifPresent(it -> {
            it.requireRecipient(me);
            notifications.delete(it.delete());
        });
    }

    public void deleteAll(PlayerIdentifier me) {
        notifications.findByRecipient(Association.forId(me)).forEach(it -> notifications.delete(it.delete()));
    }

    @Transactional(readOnly = true)
    public Optional<Notification> find(NotificationIdentifier id) {
        return notifications.findById(id);
    }

    @Transactional(readOnly = true)
    public Page<Notification> page(PlayerIdentifier me, Pageable page) {
        return notifications.findByRecipient(Association.forId(me), page);
    }

    @Transactional(readOnly = true)
    public long unread(PlayerIdentifier me) {
        return notifications.countByRecipientAndReadAtIsNull(Association.forId(me));
    }

    @Transactional(readOnly = true)
    List<NotificationIdentifier> overdue() {
        return notifications.findByExpiresAtLessThanEqual(clock.instant()).stream().map(Notification::getId).toList();
    }

    void expire(NotificationIdentifier id) {
        notifications.findById(id).ifPresent(this::remove);
    }

    /** Une seule par paire : l'instant est fixe. */
    @ApplicationModuleListener
    void on(PlayerFollowed event) {
        write(by(draft(event.followed(), NotificationType.FOLLOW, event.follower().id(), Instant.EPOCH), event.follower()), false);
    }

    @ApplicationModuleListener
    void on(ChallengeIssued event) {
        invite(event.challenge(), event.issuer(), event.opponent(), draft(event.opponent(), NotificationType.CHALLENGE_RECEIVED, event.challenge().id(), event.issuedAt())
                .about(event.topic())
                .rematchOf(event.rematchOf())
                .until(event.expiresAt()));
    }

    @ApplicationModuleListener
    void on(ChallengeReminded event) {
        invite(event.challenge(), event.issuer(), event.opponent(), draft(event.opponent(), NotificationType.CHALLENGE_RECEIVED, event.challenge().id(), event.remindedAt())
                .about(event.topic())
                .rematchOf(event.rematchOf())
                .until(event.expiresAt()));
    }

    @ApplicationModuleListener
    void on(ChallengeAccepted event) {
        withdraw(NotificationType.CHALLENGE_RECEIVED, event.challenge().id());
        Notification accepted = by(draft(event.issuer(), NotificationType.CHALLENGE_ACCEPTED, event.challenge().id(), event.acceptedAt()), event.opponent())
                .about(event.topic());
        write(rooms.find(event.room()).filter(Room::waiting).map(room -> accepted.opening(room.getId())).orElse(accepted), false);
    }

    @ApplicationModuleListener
    void on(ChallengeDeclined event) {
        withdraw(NotificationType.CHALLENGE_RECEIVED, event.challenge().id());
        write(by(draft(event.issuer(), NotificationType.CHALLENGE_DECLINED, event.challenge().id(), event.declinedAt()), event.opponent()), false);
    }

    /** L'app ferme la fenêtre de l'invitation. */
    @ApplicationModuleListener
    void on(ChallengeCancelled event) {
        withdraw(NotificationType.CHALLENGE_RECEIVED, event.challenge().id());
    }

    @ApplicationModuleListener
    void on(ChallengeExpired event) {
        withdraw(NotificationType.CHALLENGE_RECEIVED, event.challenge().id());
    }

    /** Rien si le joueur appelé est arrivé entre-temps. */
    @ApplicationModuleListener
    void on(RoomReminded event) {
        boolean absent = rooms.find(event.room()).filter(it -> it.waiting() && !it.present(event.called())).isPresent();
        if (absent) {
            replace(by(draft(event.called(), NotificationType.WIZZ, event.room().id(), event.calledAt()), event.caller())
                    .until(event.expiresAt()), false);
        }
    }

    /** Rien si le joueur absent est revenu entre-temps. */
    @ApplicationModuleListener
    void on(QuickMatchCalled event) {
        boolean awaited = quickMatches.find(event.quickMatch()).filter(it -> it.open() && it.getAnswerBefore() != null).isPresent();
        if (awaited) {
            Notification call = by(draft(event.player(), NotificationType.OPPONENT_WAITING, event.quickMatch().id(), event.calledAt()), event.caller())
                    .until(event.answerBefore());
            write(event.topic() == null ? call : call.about(event.topic()), false);
        }
    }

    /** Il est revenu : l'appel a servi. */
    @ApplicationModuleListener
    void on(QuickMatchAvailabilityChanged event) {
        if (event.availability() != Availability.AWAY) {
            withdraw(NotificationType.OPPONENT_WAITING, event.quickMatch().id());
        }
    }

    @ApplicationModuleListener
    void on(QuickMatchClosed event) {
        withdraw(NotificationType.OPPONENT_WAITING, event.quickMatch().id());
    }

    @ApplicationModuleListener
    void on(RoomEntered event) {
        withdraw(NotificationType.WIZZ, event.room().id(), event.player());
        notifications.findByTypeAndRecipientAndRoom(NotificationType.CHAT_MESSAGE, Association.forId(event.player()), Association.forId(event.room()))
                .forEach(this::remove);
    }

    @ApplicationModuleListener
    void on(ResultEntered event) {
        notifications.findByTypeAndRecipientAndGame(NotificationType.CHAT_MESSAGE, Association.forId(event.player()), Association.forId(event.game()))
                .forEach(this::remove);
    }

    /**
     * Une seule ligne par fil, qui dit le dernier message. Rien si le destinataire est au salon ou au résultat, ou s'il a déjà lu.
     * Le téléphone ne sonne qu'au premier message d'une série non lue.
     */
    @ApplicationModuleListener
    void on(MessageSent event) {
        if (there(event)) {
            return;
        }
        chats.find(event.chat()).filter(chat -> chat.unread(event.recipient()) > 0).flatMap(chat -> chat.message(event.message())).ifPresent(message -> {
            Notification notification = by(draft(event.recipient(), NotificationType.CHAT_MESSAGE, event.chat().id(), event.sentAt()), event.author())
                    .saying(message.content());
            if (event.game() != null) {
                notification.resultOf(event.game());
            } else {
                rooms.find(event.room()).filter(Room::waiting).ifPresent(room -> notification.opening(room.getId()));
            }
            boolean unread = notifications.findByTypeAndSource(NotificationType.CHAT_MESSAGE, event.chat().id()).stream()
                    .anyMatch(it -> it.getRecipient().pointsTo(event.recipient()) && it.getReadAt() == null);
            replace(unread ? notification.quietly() : notification, false);
        });
    }

    @ApplicationModuleListener
    void on(ChatRead event) {
        withdraw(NotificationType.CHAT_MESSAGE, event.chat().id(), event.player());
    }

    @ApplicationModuleListener
    void on(RoomCompleted event) {
        closed(event.room());
    }

    @ApplicationModuleListener
    void on(RoomCancelled event) {
        closed(event.room());
    }

    @ApplicationModuleListener
    void on(RoomExpired event) {
        closed(event.room());
    }

    @ApplicationModuleListener
    void on(RoomFailed event) {
        closed(event.room());
    }

    /** À qui arbitre la question, sans jamais le signalant. */
    @ApplicationModuleListener
    void on(QuestionReported event) {
        arbiters(event.topic()).forEach(arbiter -> write(
                draft(arbiter, NotificationType.QUESTION_REPORTED, event.report().id(), event.reportedAt()).about(event.topic()), false));
    }

    @ApplicationModuleListener
    void on(PlayerReported event) {
        Instant reportedAt = Objects.requireNonNull(event.lastReportedAt());
        staff().forEach(member -> write(draft(member, NotificationType.PLAYER_REPORTED, event.report().id(), reportedAt), false));
    }

    @ApplicationModuleListener
    void on(ContentNoticeReceived event) {
        staff().forEach(member -> write(draft(member, NotificationType.CONTENT_NOTICE_RECEIVED, event.notice().id(), event.receivedAt()), false));
    }

    /** Une seule par joueur : l'instant est fixe. Son profil naît du même événement : son pseudonyme peut manquer ici, l'écran le lit. */
    @ApplicationModuleListener
    void on(AccountRegistered event) {
        PlayerIdentifier player = new PlayerIdentifier(event.account().id());
        staff().forEach(member -> write(by(draft(member, NotificationType.PLAYER_REGISTERED, player.id(), Instant.EPOCH), player), false));
    }

    /**
     * Qui arbitre les signalements d'un sujet : le staff pour un sujet officiel, sinon son créateur et ses administrateurs.
     */
    @Transactional(readOnly = true)
    public List<PlayerIdentifier> arbiters(TopicIdentifier id) {
        return topics.find(id).map(topic -> topic.isOfficial() ? staff() : topic.getMembers().stream()
                .filter(member -> member.getRole() == TeamRole.CREATOR || member.getRole() == TeamRole.ADMIN)
                .map(member -> member.getPlayer().getId())
                .toList()).orElseGet(List::of);
    }

    /** Le nom du sujet, en français s'il en a un. */
    @Transactional(readOnly = true)
    public String topicName(TopicIdentifier id) {
        return topics.find(id)
                .flatMap(topic -> Optional.ofNullable(topic.getNames().get(Language.FR)).or(() -> topic.getNames().values().stream().findFirst()))
                .map(TopicName::name)
                .orElse("");
    }

    /** Les membres du staff, comme joueurs. */
    @Transactional(readOnly = true)
    public List<PlayerIdentifier> staff() {
        return accounts.staff().stream().map(account -> new PlayerIdentifier(account.id())).toList();
    }

    /** Sauf si son créateur l'a voulu. */
    @ApplicationModuleListener
    void on(TopicUnpublished event) {
        TopicUnpublishReason reason = switch (event.reason()) {
            case AUTHOR_REQUEST -> null;
            case NOT_ENOUGH_QUESTIONS -> TopicUnpublishReason.NOT_ENOUGH_QUESTIONS;
            case ACCOUNT_DELETION -> TopicUnpublishReason.ACCOUNT_DELETION;
        };
        if (reason == null) {
            return;
        }
        topics.find(event.topic())
                .filter(topic -> event.by() == null || !topic.getCreator().pointsTo(event.by()))
                .ifPresent(topic -> write(
                        draft(topic.getCreator().getId(), NotificationType.TOPIC_UNPUBLISHED, event.topic().id(), event.unpublishedAt())
                                .about(event.topic())
                                .because(reason),
                        false));
    }

    /** Rien s'il s'est ajouté lui-même, ou s'il a quitté l'équipe entre-temps. */
    @ApplicationModuleListener
    void on(TopicMemberAdded event) {
        if (!event.member().equals(event.by()) && inTeam(event.topic(), event.member())) {
            replace(by(draft(event.member(), NotificationType.TOPIC_MEMBER_ADDED, event.topic().id(), event.addedAt()), event.by())
                    .about(event.topic()), false);
        }
    }

    /** L'atelier du sujet ne lui est plus ouvert. Rien s'il y est revenu entre-temps. */
    @ApplicationModuleListener
    void on(TopicMemberRemoved event) {
        if (!inTeam(event.topic(), event.member())) {
            withdraw(NotificationType.TOPIC_MEMBER_ADDED, event.topic().id(), event.member());
        }
    }

    @ApplicationModuleListener
    void on(AccountSuspended event) {
        write(draft(new PlayerIdentifier(event.account().id()), NotificationType.ACCOUNT_SUSPENDED, event.suspension().id(), event.suspendedAt()), false);
    }

    /** Sa boîte et les notifications dont il est l'auteur, sans signal. */
    @ApplicationModuleListener
    void on(AccountDeleted event) {
        PlayerIdentifier player = new PlayerIdentifier(event.account().id());
        notifications.findByRecipient(Association.forId(player)).forEach(notifications::delete);
        notifications.findByActor(Association.forId(player)).forEach(notifications::delete);
    }

    /** Il a sous les yeux l'écran où le message apparaît. */
    private boolean there(MessageSent event) {
        return event.game() != null
                ? results.present(event.game(), event.recipient())
                : rooms.find(event.room()).filter(room -> room.present(event.recipient())).isPresent();
    }

    private boolean inTeam(TopicIdentifier topic, PlayerIdentifier player) {
        return topics.find(topic).flatMap(it -> it.member(player)).isPresent();
    }

    private Notification draft(PlayerIdentifier recipient, NotificationType type, UUID source, Instant occurredAt) {
        return new Notification(recipient, type, source, occurredAt, clock.instant());
    }

    private Notification by(Notification notification, PlayerIdentifier actor) {
        return notification.by(actor, players.find(actor).map(Player::getPseudonym).orElse(null));
    }

    /** Rien si le défi n'attend plus : son annulation a pu être traitée avant. */
    private void invite(ChallengeIdentifier challenge, PlayerIdentifier issuer, PlayerIdentifier opponent, Notification invitation) {
        boolean pending = challenges.pending(opponent).stream()
                .anyMatch(it -> it.getId().equals(challenge) && it.getExpiresAt().isAfter(clock.instant()));
        if (pending) {
            replace(by(invitation, issuer), invitation.getGame() != null);
        }
    }

    /** La nouvelle prend la place des précédentes ; un événement déjà traité, ou dépassé, ne change rien. */
    private void replace(Notification notification, boolean rematch) {
        List<Notification> previous = notifications.findByTypeAndSource(notification.getType(), notification.getSource()).stream()
                .filter(it -> it.getRecipient().equals(notification.getRecipient()))
                .toList();
        if (previous.stream().anyMatch(it -> !it.getOccurredAt().isBefore(notification.getOccurredAt()))) {
            return;
        }
        previous.forEach(this::remove);
        write(notification, rematch);
    }

    /** Une catégorie coupée n'écrit rien, un événement reçu deux fois non plus. */
    private void write(Notification notification, boolean rematch) {
        PlayerIdentifier recipient = notification.getRecipient().getId();
        NotificationType type = notification.getType();
        if (!type.mandatory() && !preferences.enabled(recipient, type.category(rematch))) {
            return;
        }
        boolean written = notifications.findByTypeAndSource(type, notification.getSource()).stream()
                .anyMatch(it -> it.getRecipient().equals(notification.getRecipient())
                        && it.getOccurredAt().equals(notification.getOccurredAt()));
        if (!written) {
            notifications.save(notification);
        }
    }

    /** L'action proposée n'est plus possible : la notification quitte la boîte. */
    private void withdraw(NotificationType type, UUID source) {
        notifications.findByTypeAndSource(type, source).forEach(this::remove);
    }

    /** La même chose pour un seul destinataire. */
    private void withdraw(NotificationType type, UUID source, PlayerIdentifier recipient) {
        notifications.findByTypeAndSource(type, source).stream()
                .filter(it -> it.getRecipient().pointsTo(recipient))
                .forEach(this::remove);
    }

    private void remove(Notification notification) {
        notifications.delete(notification.delete());
    }

    private void closed(RoomIdentifier room) {
        withdraw(NotificationType.WIZZ, room.id());
        notifications.findByRoom(Association.forId(room)).forEach(it -> notifications.save(it.closeRoom()));
    }
}
