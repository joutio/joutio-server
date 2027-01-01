package com.joutio.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.identity.event.AccountEvent.AccountRegistered;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeExpired;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeIssued;
import com.joutio.matchmaking.event.ChallengeEvent.ChallengeReminded;
import com.joutio.matchmaking.event.RoomEvent.RoomCancelled;
import com.joutio.matchmaking.event.RoomEvent.RoomCompleted;
import com.joutio.matchmaking.event.RoomEvent.RoomEntered;
import com.joutio.matchmaking.event.RoomEvent.RoomExpired;
import com.joutio.matchmaking.event.RoomEvent.RoomFailed;
import com.joutio.matchmaking.event.QuickMatchEvent.QuickMatchCalled;
import com.joutio.matchmaking.event.RoomEvent.RoomReminded;
import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.service.QuickMatchService;
import com.joutio.matchmaking.valueobject.Availability;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.service.ChallengeService;
import com.joutio.matchmaking.service.RoomService;
import com.joutio.matchmaking.valueobject.RoomFailureReason;
import com.joutio.moderation.event.PlayerReportEvent.PlayerReported;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReported;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.identifier.ReportedPlayerIdentifier;
import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.moderation.identifier.ReportedQuestionIdentifier;
import com.joutio.notification.aggregate.Notification;
import com.joutio.notification.identifier.NotificationIdentifier;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.notification.valueobject.NotificationType;
import com.joutio.notification.valueobject.PushPlatform;
import com.joutio.notification.valueobject.PushToken;
import com.joutio.notification.valueobject.TopicUnpublishReason;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
import com.joutio.player.service.PlayerService;
import com.joutio.presence.service.VisitService;
import com.joutio.shared.problem.Problem;
import com.joutio.topic.event.TopicEvent.TopicUnpublished;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicTeamService;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.UnpublicationReason;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NotificationServiceTests {

    @Autowired NotificationService notifications;
    @Autowired NotificationPreferencesService preferences;
    @Autowired PushDeviceService devices;
    @Autowired ChallengeService challenges;
    @Autowired RoomService rooms;
    @Autowired QuickMatchService quickMatches;
    @Autowired FollowService follows;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired TopicTeamService team;
    @Autowired ApplicationEventPublisher events;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient jdbc;
    @MockitoSpyBean VisitService presence;

    PlayerIdentifier ada;
    PlayerIdentifier bob;
    TopicIdentifier topic;

    @BeforeEach
    void playersAndTopic() {
        doReturn(true).when(presence).online(any());
        ada = player();
        bob = player();
        topic = topic(ada);
        // Leur inscription s'annonce au staff : elle ne doit pas atteindre qui le devient dans un test.
        awaitReactions();
    }

    @Test
    void aFollowIsAnnouncedToTheFollowedPlayer() {
        follows.follow(ada, bob);
        Notification notification = only(bob);

        assertThat(notification.getType()).isEqualTo(NotificationType.FOLLOW);
        assertThat(notification.getActor().getId()).isEqualTo(ada);
        assertThat(notification.getPseudonym()).isEqualTo(players.find(ada).orElseThrow().getPseudonym());
        assertThat(notification.getSource()).isEqualTo(ada.id());
        assertThat(inbox(ada)).isEmpty();
    }

    @Test
    void aFollowerIsAnnouncedOnce() {
        follows.follow(ada, bob);
        awaitReactions();
        follows.unfollow(ada, bob);
        follows.follow(ada, bob);

        assertThat(only(bob).getType()).isEqualTo(NotificationType.FOLLOW);
    }

    @Test
    void anIssuedChallengeInvitesTheOpponentUntilItsDeadline() {
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        Notification notification = only(bob);

        assertThat(notification.getType()).isEqualTo(NotificationType.CHALLENGE_RECEIVED);
        assertThat(notification.getSource()).isEqualTo(challenge.id());
        assertThat(notification.getTopic().getId()).isEqualTo(topic);
        assertThat(notification.getExpiresAt()).isAfter(Instant.now());
    }

    @Test
    void aReminderReplacesTheInvitation() {
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        Notification first = only(bob);
        notifications.read(first.getId(), bob);

        ChallengeReminded reminder = new ChallengeReminded(challenge, ada, bob, topic, null, first.getExpiresAt(), Instant.now().truncatedTo(ChronoUnit.MILLIS).plusSeconds(1));
        publish(reminder);
        Notification second = only(bob);
        publish(reminder);

        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(second.getReadAt()).isNull();
        assertThat(only(bob).getId()).isEqualTo(second.getId());
    }

    @Test
    void anAcceptedChallengeDeletesTheInvitationAndTellsTheIssuer() {
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        awaitReactions();
        challenges.accept(challenge, bob);

        assertThat(inbox(bob)).isEmpty();
        assertThat(only(ada)).satisfies(it -> {
            assertThat(it.getType()).isEqualTo(NotificationType.CHALLENGE_ACCEPTED);
            assertThat(it.getActor().getId()).isEqualTo(bob);
            assertThat(it.getSource()).isEqualTo(challenge.id());
        });
    }

    @Test
    void anAcceptedChallengeOpensItsRoomUntilTheRoomCloses() {
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        awaitReactions();
        challenges.accept(challenge, bob);
        RoomIdentifier room = rooms.waiting(ada).getFirst().getId();
        assertThat(only(ada).getRoom().getId()).isEqualTo(room);

        rooms.cancel(room, ada);

        assertThat(only(ada)).satisfies(it -> {
            assertThat(it.getType()).isEqualTo(NotificationType.CHALLENGE_ACCEPTED);
            assertThat(it.getRoom()).isNull();
        });
    }

    @Test
    void aDeclinedChallengeDeletesTheInvitationAndTellsTheIssuer() {
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        awaitReactions();
        challenges.decline(challenge, bob);

        assertThat(inbox(bob)).isEmpty();
        assertThat(only(ada).getType()).isEqualTo(NotificationType.CHALLENGE_DECLINED);
    }

    @Test
    void aCancelledChallengeDeletesTheInvitation() {
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        only(bob);
        challenges.cancel(challenge, ada);

        assertThat(inbox(bob)).isEmpty();
    }

    @Test
    void anExpiredChallengeDeletesTheInvitation() {
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        only(bob);
        publish(new ChallengeExpired(challenge, ada, bob));

        assertThat(inbox(bob)).isEmpty();
    }

    @Test
    void aChallengeCancelledFirstLeavesNoNotification() {
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        awaitReactions();
        challenges.cancel(challenge, ada);
        awaitReactions();

        publish(new ChallengeIssued(challenge, ada, bob, topic, null, Instant.now().plusSeconds(3600), Instant.now().plusSeconds(1)));

        assertThat(inbox(bob)).isEmpty();
    }

    @Test
    void aCallIsAWizzThatReplacesThePreviousOne() {
        RoomIdentifier room = room();
        rooms.enter(room, ada);
        rooms.remind(room, ada);
        awaitReactions();
        Notification first = ofType(bob, NotificationType.WIZZ);
        assertThat(first.getSource()).isEqualTo(room.id());
        assertThat(first.getActor().getId()).isEqualTo(ada);

        publish(new RoomReminded(room, List.of(ada, bob), ada, bob, topic, first.getExpiresAt(), Instant.now().plusSeconds(20)));

        assertThat(ofType(bob, NotificationType.WIZZ).getId()).isNotEqualTo(first.getId());
    }

    @Test
    void anAbsentPlayerLearnsThatAnOpponentWaitsUntilTheyReturn() {
        QuickMatchIdentifier quickMatch = quickMatches.open(bob, topic);
        quickMatches.become(bob, Availability.AWAY);
        awaitReactions();
        Instant answerBefore = Instant.now().plusSeconds(300).truncatedTo(ChronoUnit.MICROS);
        QuickMatchCalled call = new QuickMatchCalled(quickMatch, bob, ada, topic, Instant.now(), answerBefore);
        publish(call);
        assertThat(inbox(bob)).isEmpty();

        jdbc.sql("update quick_match set answer_before = now() + interval '5 minutes' where id = ?").param(quickMatch.id()).update();
        publish(call);
        Notification waiting = only(bob);
        assertThat(waiting.getType()).isEqualTo(NotificationType.OPPONENT_WAITING);
        assertThat(waiting.pushed()).isTrue();
        assertThat(waiting.getActor().getId()).isEqualTo(ada);
        assertThat(waiting.getTopic().getId()).isEqualTo(topic);
        assertThat(waiting.getExpiresAt()).isEqualTo(answerBefore);

        quickMatches.become(bob, Availability.PRESENT);
        awaitReactions();
        assertThat(inbox(bob)).isEmpty();
        quickMatches.close(bob);
    }

    @Test
    void aPlayerAlreadyInTheRoomIsNotCalled() {
        RoomIdentifier room = room();
        rooms.enter(room, bob);
        awaitReactions();

        publish(new RoomReminded(room, List.of(ada, bob), ada, bob, topic, Instant.now().plusSeconds(3600), Instant.now()));

        assertThat(inbox(bob)).noneMatch(it -> it.getType() == NotificationType.WIZZ);
    }

    @Test
    void enteringTheRoomDeletesTheWizzOfThatPlayer() {
        RoomIdentifier room = called();

        publish(new RoomEntered(room, List.of(ada, bob), ada));
        assertThat(ofType(bob, NotificationType.WIZZ).getExpiresAt()).isAfter(Instant.now().plusSeconds(60));
        publish(new RoomEntered(room, List.of(ada, bob), bob));
        assertThat(inbox(bob)).noneMatch(it -> it.getType() == NotificationType.WIZZ);
    }

    @Test
    void aWizzPastItsDeadlineIsDeletedWithoutAnyEvent() {
        RoomIdentifier room = called();

        publish(new RoomReminded(room, List.of(ada, bob), ada, bob, topic, Instant.now().plusSeconds(2), Instant.now().plusSeconds(20)));

        await().atMost(Duration.ofSeconds(8)).until(() -> inbox(bob).stream().noneMatch(it -> it.getType() == NotificationType.WIZZ));
    }

    @Test
    void aCompletedRoomDeletesItsWizz() {
        RoomIdentifier room = called();
        assertWithdrawn(new RoomCompleted(room, List.of(ada, bob), new GameIdentifier(UUID.randomUUID()), ada, true));
    }

    @Test
    void aCancelledRoomDeletesItsWizz() {
        assertWithdrawn(new RoomCancelled(called(), List.of(ada, bob)));
    }

    @Test
    void anExpiredRoomDeletesItsWizz() {
        assertWithdrawn(new RoomExpired(called(), List.of(ada, bob)));
    }

    @Test
    void aFailedRoomDeletesItsWizz() {
        assertWithdrawn(new RoomFailed(called(), List.of(ada, bob), RoomFailureReason.values()[0]));
    }

    @Test
    void aReportNeverNamesItsAuthor() {
        QuestionReportIdentifier report = new QuestionReportIdentifier(UUID.randomUUID());
        publish(reported(report));

        assertThat(only(ada)).satisfies(it -> {
            assertThat(it.getType()).isEqualTo(NotificationType.QUESTION_REPORTED);
            assertThat(it.getActor()).isNull();
            assertThat(it.getPseudonym()).isNull();
            assertThat(it.getSource()).isEqualTo(report.id());
            assertThat(it.getTopic().getId()).isEqualTo(topic);
        });
        assertRefused(() -> new Notification(ada, NotificationType.QUESTION_REPORTED, UUID.randomUUID(), Instant.now(), Instant.now()).by(bob, null),
                "urn:joutio:notification:anonymousActor");
    }

    @Test
    void theAdminsOfATopicJudgeItsReportsNotItsWriters() {
        PlayerIdentifier writer = player();
        member(topic, bob, TeamRole.ADMIN);
        member(topic, writer, TeamRole.WRITER);

        publish(reported(new QuestionReportIdentifier(UUID.randomUUID())));

        assertThat(only(ada).getType()).isEqualTo(NotificationType.QUESTION_REPORTED);
        assertThat(only(bob).getType()).isEqualTo(NotificationType.QUESTION_REPORTED);
        assertThat(inbox(writer)).isEmpty();
    }

    @Test
    void theReportsOfAnOfficialTopicGoToTheStaff() {
        jdbc.sql("update topic set official = true where id = ?").param(topic.id()).update();
        accounts.grantStaff(new AccountIdentifier(bob.id()));

        publish(reported(new QuestionReportIdentifier(UUID.randomUUID())));

        assertThat(only(bob).getType()).isEqualTo(NotificationType.QUESTION_REPORTED);
        assertThat(inbox(ada)).isEmpty();
    }

    @Test
    void aReportedPlayerIsAnnouncedToTheStaff() {
        accounts.grantStaff(new AccountIdentifier(bob.id()));
        PlayerReportIdentifier report = new PlayerReportIdentifier(UUID.randomUUID());

        publish(new PlayerReported(new ReportedPlayerIdentifier(UUID.randomUUID()), report, ada, 1, 1,
                Instant.now().truncatedTo(ChronoUnit.MILLIS), 1));

        assertThat(only(bob)).satisfies(it -> {
            assertThat(it.getType()).isEqualTo(NotificationType.PLAYER_REPORTED);
            assertThat(it.getSource()).isEqualTo(report.id());
            assertThat(it.getActor()).isNull();
        });
        assertThat(inbox(ada)).isEmpty();
    }

    @Test
    void aNewPlayerIsAnnouncedToTheStaffOnce() {
        accounts.grantStaff(new AccountIdentifier(bob.id()));

        PlayerIdentifier cleo = player();
        awaitReactions();
        publish(new AccountRegistered(new AccountIdentifier(cleo.id())));

        assertThat(only(bob)).satisfies(it -> {
            assertThat(it.getType()).isEqualTo(NotificationType.PLAYER_REGISTERED);
            assertThat(it.getSource()).isEqualTo(cleo.id());
            assertThat(it.getActor().getId()).isEqualTo(cleo);
        });
        assertThat(inbox(ada)).isEmpty();
    }

    @Test
    void aRepeatedEventWritesOneNotification() {
        QuestionReported event = reported(new QuestionReportIdentifier(UUID.randomUUID()));
        publish(event);
        Notification first = only(ada);
        publish(event);

        assertThat(only(ada).getId()).isEqualTo(first.getId());
    }

    @Test
    void anUnpublicationNotAskedByItsCreatorWarnsThemEachTime() {
        Instant first = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        publish(unpublished(UnpublicationReason.NOT_ENOUGH_QUESTIONS, null, first));
        publish(unpublished(UnpublicationReason.ACCOUNT_DELETION, null, first.plusSeconds(60)));

        assertThat(inbox(ada)).extracting(Notification::getType).containsOnly(NotificationType.TOPIC_UNPUBLISHED).hasSize(2);
        assertThat(inbox(ada)).extracting(Notification::getReason)
                .containsExactlyInAnyOrder(TopicUnpublishReason.NOT_ENOUGH_QUESTIONS, TopicUnpublishReason.ACCOUNT_DELETION);
    }

    @Test
    void anUnpublicationAskedByItsCreatorIsNotNotified() {
        publish(unpublished(UnpublicationReason.AUTHOR_REQUEST, bob, Instant.now()));
        publish(unpublished(UnpublicationReason.NOT_ENOUGH_QUESTIONS, ada, Instant.now()));

        assertThat(inbox(ada)).isEmpty();
    }

    @Test
    void eachSuspensionIsAnnouncedWhateverThePreferences() {
        AccountIdentifier account = new AccountIdentifier(bob.id());
        preferences.disable(bob, NotificationCategory.QUESTION);
        accounts.suspend(account, SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        awaitReactions();
        accounts.reinstate(account, com.joutio.identity.valueobject.ReinstatementReason.MANUAL, null, AccountIdentifier.SYSTEM);
        accounts.suspend(account, SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        awaitReactions();

        assertThat(inbox(bob)).extracting(Notification::getType).containsExactly(NotificationType.ACCOUNT_SUSPENDED, NotificationType.ACCOUNT_SUSPENDED);
        assertThat(inbox(bob)).extracting(Notification::getSource).doesNotHaveDuplicates();
    }

    @Test
    void aDisabledCategoryWritesNothing() {
        preferences.disable(bob, NotificationCategory.ROOM);
        preferences.disable(bob, NotificationCategory.FOLLOW);
        preferences.disable(ada, NotificationCategory.QUESTION);
        challenges.issue(ada, bob, topic, null);
        follows.follow(ada, bob);
        publish(reported(new QuestionReportIdentifier(UUID.randomUUID())));

        assertThat(inbox(bob)).isEmpty();
        assertThat(inbox(ada)).isEmpty();
        preferences.enable(bob, NotificationCategory.FOLLOW);
        preferences.enable(bob, NotificationCategory.FOLLOW);
        assertThat(preferences.enabled(bob, NotificationCategory.FOLLOW)).isTrue();
        assertThat(preferences.enabled(bob, NotificationCategory.ROOM)).isFalse();
    }

    @Test
    void aRematchHasItsOwnCategory() {
        preferences.disable(bob, NotificationCategory.REMATCH);
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        assertThat(only(bob).getType()).isEqualTo(NotificationType.CHALLENGE_RECEIVED);

        notifications.deleteAll(bob);
        publish(new ChallengeReminded(challenge, ada, bob, topic, new GameIdentifier(UUID.randomUUID()), Instant.now().plusSeconds(60), Instant.now().plusSeconds(1)));

        assertThat(inbox(bob)).isEmpty();
    }

    @Test
    void anAddedMemberIsToldWhoAddedThemToWhichTopicUntilTheyLeave() {
        managedByAda();
        team.add(topic, ada, bob, TeamRole.WRITER);

        assertThat(only(bob)).satisfies(it -> {
            assertThat(it.getType()).isEqualTo(NotificationType.TOPIC_MEMBER_ADDED);
            assertThat(it.getActor().getId()).isEqualTo(ada);
            assertThat(it.getTopic().getId()).isEqualTo(topic);
            assertThat(it.getSource()).isEqualTo(topic.id());
        });
        assertThat(inbox(ada)).isEmpty();

        team.remove(topic, ada, bob);

        assertThat(inbox(bob)).isEmpty();
    }

    @Test
    void aDisabledTopicCategorySilencesTheAddition() {
        managedByAda();
        preferences.disable(bob, NotificationCategory.QUESTION);
        team.add(topic, ada, bob, TeamRole.WRITER);

        assertThat(inbox(bob)).isEmpty();
    }

    /** Seul un créateur Premium ajoute un membre. */
    void managedByAda() {
        accounts.grantPremium(new AccountIdentifier(ada.id()), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
    }

    @Test
    void theAccountCategoryCannotBeDisabled() {
        assertRefused(() -> preferences.disable(ada, NotificationCategory.ACCOUNT), "urn:joutio:notification:mandatoryCategory");
        preferences.enable(ada, NotificationCategory.ACCOUNT);
        assertThat(preferences.enabled(ada, NotificationCategory.ACCOUNT)).isTrue();
    }

    @Test
    void simultaneousChoicesKeepOnePreferenceRow() throws Exception {
        var together = new CyclicBarrier(2);
        try (var threads = Executors.newFixedThreadPool(2)) {
            var both = IntStream.range(0, 2).mapToObj(it -> threads.submit(() -> {
                together.await();
                preferences.disable(ada, NotificationCategory.FOLLOW);
                return null;
            })).toList();
            for (var one : both) {
                one.get();
            }
        }
        assertThat(jdbc.sql("select count(*) from notification_preferences where player = ?").param(ada.id()).query(Integer.class).single()).isOne();
    }

    @Test
    void onlyTheRecipientReadsAndDeletes() {
        follows.follow(ada, bob);
        NotificationIdentifier id = only(bob).getId();

        assertRefused(() -> notifications.read(id, ada), "urn:joutio:notification:notRecipient");
        assertRefused(() -> notifications.delete(id, ada), "urn:joutio:notification:notRecipient");
        assertThat(notifications.unread(bob)).isOne();
        notifications.read(id, bob);
        Instant readAt = only(bob).getReadAt();
        notifications.read(id, bob);
        assertThat(only(bob).getReadAt()).isEqualTo(readAt);
        assertThat(notifications.unread(bob)).isZero();
        notifications.delete(id, bob);
        notifications.delete(id, bob);
        notifications.read(id, bob);
        assertThat(inbox(bob)).isEmpty();
    }

    @Test
    void theWholeInboxIsReadOrDeletedAtOnce() {
        follows.follow(ada, bob);
        challenges.issue(ada, bob, topic, null);
        awaitReactions();

        notifications.readAll(bob);
        assertThat(notifications.unread(bob)).isZero();
        assertThat(inbox(bob)).hasSize(2);
        notifications.deleteAll(bob);
        assertThat(inbox(bob)).isEmpty();
    }

    @Test
    void aDeletedAccountLeavesNoNotification() {
        follows.follow(ada, bob);
        follows.follow(bob, ada);
        preferences.disable(bob, NotificationCategory.ROOM);
        devices.register(bob, "installation-bob-" + bob.id().toString().substring(0, 8), new PushToken("ExpoPushToken[" + bob.id() + "]"), PushPlatform.IOS);
        awaitReactions();

        accounts.delete(new AccountIdentifier(bob.id()));
        awaitReactions();

        assertThat(inbox(bob)).isEmpty();
        assertThat(inbox(ada)).isEmpty();
        assertThat(preferences.enabled(bob, NotificationCategory.ROOM)).isTrue();
        assertThat(devices.of(bob)).isEmpty();
    }

    @Test
    void withoutExpoNothingIsQueued() {
        devices.register(bob, "installation-" + bob.id(), new PushToken("ExpoPushToken[" + bob.id() + "]"), PushPlatform.IOS);
        challenges.issue(ada, bob, topic, null);
        only(bob);

        assertThat(jdbc.sql("select count(*) from push_message").query(Integer.class).single()).isZero();
    }

    PlayerIdentifier player() {
        AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
        accounts.register(id, new Email(id.id() + "@joutio.test"), null);
        PlayerIdentifier player = new PlayerIdentifier(id.id());
        await().until(() -> players.find(player).isPresent());
        return player;
    }

    TopicIdentifier topic(PlayerIdentifier creator) {
        TopicIdentifier id = new TopicIdentifier(UUID.randomUUID());
        jdbc.sql("insert into topic (id, creator, category, search_text, official, closed, updated_by, status, plays, created_at, updated_at, version) values (?, ?, 'HISTORY', '', false, false, gen_random_uuid(), 'PUBLISHED', 0, now(), now(), 0)").params(id.id(), creator.id()).update();
        jdbc.sql("insert into topic_names (topic_id, language, name) values (?, 'FR', 'Histoire')").param(id.id()).update();
        member(id, creator, TeamRole.CREATOR);
        return id;
    }

    void member(TopicIdentifier topic, PlayerIdentifier player, TeamRole role) {
        jdbc.sql("insert into topic_member (id, topic, player, role, added_at) values (gen_random_uuid(), ?, ?, ?, now())")
                .params(topic.id(), player.id(), role.name()).update();
    }

    /** Le salon d'un défi accepté, où personne n'est encore entré. */
    RoomIdentifier room() {
        ChallengeIdentifier challenge = challenges.issue(ada, bob, topic, null);
        awaitReactions();
        challenges.accept(challenge, bob);
        awaitReactions();
        notifications.deleteAll(ada);
        notifications.deleteAll(bob);
        return rooms.waiting(ada).getFirst().getId();
    }

    /** Ada attend dans le salon et appelle Bob. */
    RoomIdentifier called() {
        RoomIdentifier room = room();
        rooms.enter(room, ada);
        rooms.remind(room, ada);
        awaitReactions();
        return room;
    }

    void assertWithdrawn(Object roomEvent) {
        publish(roomEvent);
        assertThat(inbox(bob)).noneMatch(it -> it.getType() == NotificationType.WIZZ);
    }

    QuestionReported reported(QuestionReportIdentifier report) {
        return new QuestionReported(new ReportedQuestionIdentifier(UUID.randomUUID()), report, new QuestionIdentifier(UUID.randomUUID()), topic,
                1, 1, Instant.now().truncatedTo(ChronoUnit.MILLIS));
    }

    TopicUnpublished unpublished(UnpublicationReason reason, PlayerIdentifier by, Instant at) {
        return new TopicUnpublished(topic, List.of(ada), reason, by, at);
    }

    void publish(Object event) {
        transactions.executeWithoutResult(status -> events.publishEvent(event));
        awaitReactions();
    }

    void awaitReactions() {
        await().until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Integer.class).single() == 0);
    }

    List<Notification> inbox(PlayerIdentifier player) {
        awaitReactions();
        return notifications.page(player, PageRequest.of(0, 50, Sort.by(Sort.Direction.DESC, "createdAt"))).getContent();
    }

    Notification only(PlayerIdentifier player) {
        List<Notification> inbox = inbox(player);
        assertThat(inbox).hasSize(1);
        return inbox.getFirst();
    }

    Notification ofType(PlayerIdentifier player, NotificationType type) {
        return inbox(player).stream().filter(it -> it.getType() == type).findFirst().orElseThrow();
    }

    static void assertRefused(ThrowingCallable action, String type) {
        assertThatThrownBy(action).isInstanceOfSatisfying(Problem.class, it -> assertThat(it.getBody().getType()).hasToString(type));
    }
}
