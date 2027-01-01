package com.joutio.screen.service;

import com.joutio.chat.event.ChatEvent;
import com.joutio.chat.event.ChatEvent.ChatDeleted;
import com.joutio.chat.event.ChatEvent.ChatRead;
import com.joutio.chat.event.ChatEvent.MessageSent;
import com.joutio.collection.event.LoadoutEvent;
import com.joutio.collection.event.OwnedCosmeticEvent;
import com.joutio.game.event.GameEvent;
import com.joutio.game.event.GameEvent.GameCancelled;
import com.joutio.game.event.GameEvent.GameCreated;
import com.joutio.game.event.GameEvent.GameEnded;
import com.joutio.game.event.GameResultEvent;
import com.joutio.identity.event.AccountEvent;
import com.joutio.identity.event.AccountEvent.AccountBirthDateUpdated;
import com.joutio.identity.event.AccountEvent.AccountPremiumExpired;
import com.joutio.identity.event.AccountEvent.AccountPremiumGranted;
import com.joutio.identity.event.AccountEvent.AccountPremiumRevoked;
import com.joutio.identity.event.AccountEvent.AccountReinstated;
import com.joutio.identity.event.AccountEvent.AccountStaffGranted;
import com.joutio.identity.event.AccountEvent.AccountStaffRevoked;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.identity.event.AccountEvent.AccountTermsAccepted;
import com.joutio.identity.event.AccountEvent.SocialProviderLinked;
import com.joutio.identity.service.AccountService;
import com.joutio.matchmaking.event.ChallengeEvent;
import com.joutio.matchmaking.event.MatchmakingEvent;
import com.joutio.matchmaking.event.QuickMatchEvent;
import com.joutio.matchmaking.event.RoomEvent;
import com.joutio.matchmaking.service.MatchmakingService;
import com.joutio.media.event.MediaEvent;
import com.joutio.moderation.event.BugReportEvent;
import com.joutio.moderation.event.ContentNoticeDecided;
import com.joutio.moderation.event.ContentNoticeReceived;
import com.joutio.moderation.event.PlayerReportEvent;
import com.joutio.moderation.event.PlayerReportEvent.PlayerReportReviewed;
import com.joutio.moderation.event.PlayerReportEvent.PlayerReported;
import com.joutio.moderation.event.QuestionReportEvent;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReportDismissed;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReportResolved;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReported;
import com.joutio.notification.event.NotificationEvent;
import com.joutio.notification.event.NotificationEvent.NotificationCreated;
import com.joutio.notification.event.NotificationPreferencesEvent;
import com.joutio.player.event.BlockEvent;
import com.joutio.player.event.FollowEvent;
import com.joutio.player.event.PlayerEvent;
import com.joutio.player.event.PlayerEvent.PlayerBannerUpdated;
import com.joutio.player.event.PlayerEvent.PlayerBioUpdated;
import com.joutio.player.event.PlayerEvent.PlayerCountryUpdated;
import com.joutio.player.event.PlayerEvent.PlayerLanguageUpdated;
import com.joutio.player.event.PlayerEvent.PlayerPseudonymUpdated;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.service.BroadcastService;
import com.joutio.presence.service.PlayerQueueService;
import com.joutio.presence.valueobject.BroadcastQueue;
import com.joutio.presence.valueobject.PlayerQueue;
import com.joutio.progression.event.DuelGainsEvent.DuelRecorded;
import com.joutio.progression.event.EarnedBadgeEvent.BadgeEarned;
import com.joutio.screen.view.FeedSignal;
import com.joutio.screen.view.FeedSignal.Type;
import com.joutio.screen.view.SearchesSignal;
import com.joutio.topic.event.QuestionEvent;
import com.joutio.topic.event.QuestionEvent.QuestionDifficultyUpdated;
import com.joutio.topic.event.TopicEvent;
import com.joutio.topic.event.TopicEvent.TopicMemberRemoved;
import com.joutio.topic.event.TopicFollowEvent;
import com.joutio.topic.service.TopicService;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.scheduling.annotation.Async;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Le fil personnel, {@code /user/queue/feed} : dit aux joueurs connectés ce qui vient d'être validé. Un signal perdu n'est
 * jamais rejoué, le client relit ses écrans à chaque reconnexion.
 */
@Service
@Async
@RequiredArgsConstructor
class FeedService {

    private final PlayerQueueService messages;
    private final BroadcastService broadcasts;
    private final MatchmakingService matchmakings;
    private final TopicService topics;
    private final AccountService accounts;
    private final NotificationsScreenService notifications;

    @TransactionalEventListener
    void on(BlockEvent event) {
        signal(event.blocker(), Type.BLOCKS, event.blocked().id());
        signal(event.blocked(), Type.BLOCKS, event.blocker().id());
    }

    @TransactionalEventListener
    void on(FollowEvent event) {
        signal(event.follower(), Type.FOLLOWS, event.followed().id());
        signal(event.followed(), Type.FOLLOWS, event.follower().id());
    }

    @TransactionalEventListener({PlayerPseudonymUpdated.class, PlayerBioUpdated.class, PlayerCountryUpdated.class, PlayerBannerUpdated.class})
    void onProfile(PlayerEvent event) {
        signal(event.player(), Type.PROFILE);
    }

    @TransactionalEventListener
    void on(PlayerLanguageUpdated event) {
        signal(event.player(), Type.SETTINGS);
    }

    @TransactionalEventListener({SocialProviderLinked.class, AccountBirthDateUpdated.class, AccountTermsAccepted.class, AccountStaffGranted.class, AccountStaffRevoked.class})
    void onAccount(AccountEvent event) {
        signal(player(event), Type.ACCOUNT);
    }

    @TransactionalEventListener({AccountPremiumGranted.class, AccountPremiumRevoked.class, AccountPremiumExpired.class})
    void onPremium(AccountEvent event) {
        signal(player(event), Type.ACCOUNT, Type.PROFILE, Type.COLLECTION);
        signalStaff();
    }

    @TransactionalEventListener({AccountSuspended.class, AccountReinstated.class})
    void onSuspension(AccountEvent event) {
        signal(player(event), Type.ACCOUNT, Type.PROFILE);
        signalStaff();
    }

    @TransactionalEventListener
    void on(TopicFollowEvent event) {
        signal(event.player(), Type.FOLLOWED_TOPICS, event.topic().id());
    }

    @TransactionalEventListener
    void on(TopicEvent event) {
        event.team().forEach(player -> signal(player, Type.WORKSHOP, event.topic().id()));
        if (event instanceof TopicMemberRemoved removed) {
            signal(removed.member(), Type.WORKSHOP, event.topic().id());
        }
        signalStaff();
    }

    @TransactionalEventListener
    void on(QuestionEvent event) {
        topics.team(event.topic()).forEach(player -> signal(player, Type.WORKSHOP, event.topic().id()));
        // Une difficulté se corrige au fil des parties : rien à modérer.
        if (!(event instanceof QuestionDifficultyUpdated)) {
            signalStaff();
        }
    }

    @TransactionalEventListener({QuestionReported.class, QuestionReportResolved.class, QuestionReportDismissed.class})
    void on(QuestionReportEvent event) {
        topics.team(event.topic()).forEach(player -> signal(player, Type.WORKSHOP, event.topic().id()));
        signalStaff();
    }

    @TransactionalEventListener({PlayerReported.class, PlayerReportReviewed.class})
    void on(PlayerReportEvent event) {
        signalStaff();
    }

    @TransactionalEventListener({ContentNoticeReceived.class, ContentNoticeDecided.class})
    void onContentNotice() {
        signalStaff();
    }

    @TransactionalEventListener(BugReportEvent.class)
    void onBugReport() {
        signalStaff();
    }

    @TransactionalEventListener({GameCreated.class, GameEnded.class, GameCancelled.class})
    void on(GameEvent event) {
        event.players().forEach(player -> signal(player, Type.GAMES, event.game().id()));
    }

    /** L'autre joueur seul : son écran de résultat dit qui est là. */
    @TransactionalEventListener
    void on(GameResultEvent event) {
        signal(event.opponent(), Type.GAMES, event.game().id());
    }

    @TransactionalEventListener
    void on(DuelRecorded event) {
        signal(event.player(), Type.GAME_GAINS, event.game().id());
        signal(event.player(), Type.PROGRESSION);
    }

    @TransactionalEventListener
    void on(BadgeEarned event) {
        signal(event.player(), Type.PROGRESSION);
    }

    @TransactionalEventListener
    void on(OwnedCosmeticEvent event) {
        signal(event.player(), Type.COLLECTION);
    }

    @TransactionalEventListener
    void on(LoadoutEvent event) {
        signal(event.player(), Type.COLLECTION, Type.PROFILE);
    }

    @TransactionalEventListener
    void on(ChallengeEvent event) {
        signal(event.issuer(), Type.CHALLENGES, event.challenge().id());
        signal(event.opponent(), Type.CHALLENGES, event.challenge().id());
    }

    @TransactionalEventListener
    void on(RoomEvent event) {
        event.players().forEach(player -> signal(player, Type.ROOMS, event.room().id()));
    }

    /** Un fil se lit au salon ou au résultat : le signal nomme les deux. */
    @TransactionalEventListener
    void on(ChatEvent event) {
        List<PlayerIdentifier> concerned = switch (event) {
            case MessageSent sent -> List.of(sent.author(), sent.recipient());
            case ChatRead read -> List.of(read.player());
            case ChatDeleted deleted -> deleted.players();
        };
        List<String> screens = new ArrayList<>();
        if (event.room() != null) {
            screens.add(event.room().id().toString());
        }
        if (event.game() != null) {
            screens.add(event.game().id().toString());
        }
        concerned.forEach(player -> messages.send(player, PlayerQueue.FEED, new FeedSignal(Type.CHATS, screens)));
    }

    @TransactionalEventListener
    void on(MatchmakingEvent event) {
        signal(event.player(), Type.MATCHMAKINGS, event.matchmaking().id());
    }

    @TransactionalEventListener
    void on(QuickMatchEvent event) {
        signal(event.player(), Type.QUICK_MATCHES, event.quickMatch().id());
    }

    /** Tous le savent : la pastille de l'éclair, et la liste de ceux qui attendent un adversaire se relit. */
    @TransactionalEventListener({MatchmakingEvent.class, QuickMatchEvent.class})
    void onSearches() {
        broadcasts.send(BroadcastQueue.SEARCHES, new SearchesSignal(matchmakings.waiting()));
    }

    @TransactionalEventListener
    void on(NotificationEvent event) {
        signal(event.recipient(), Type.NOTIFICATIONS);
    }

    @TransactionalEventListener
    void on(NotificationPreferencesEvent event) {
        signal(event.player(), Type.SETTINGS);
    }

    @TransactionalEventListener(fallbackExecution = true)
    void on(MediaEvent event) {
        signalStaff();
    }

    /** Le toast : la ligne composée, relue après validation. */
    @TransactionalEventListener
    void toast(NotificationCreated event) {
        notifications.item(event.recipient(), event.notification())
                .ifPresent(item -> messages.send(event.recipient(), PlayerQueue.NOTIFICATIONS, item));
    }

    private static PlayerIdentifier player(AccountEvent event) {
        return new PlayerIdentifier(event.account().id());
    }

    /** Quelque chose a changé dans ce que le staff administre. */
    private void signalStaff() {
        accounts.staff().forEach(account -> signal(new PlayerIdentifier(account.id()), Type.MODERATION));
    }

    /** Un signal qui porte sur le joueur lui-même. */
    private void signal(PlayerIdentifier player, Type... types) {
        for (Type type : types) {
            messages.send(player, PlayerQueue.FEED, new FeedSignal(type, List.of()));
        }
    }

    private void signal(PlayerIdentifier player, Type type, UUID id) {
        messages.send(player, PlayerQueue.FEED, new FeedSignal(type, List.of(id.toString())));
    }
}
