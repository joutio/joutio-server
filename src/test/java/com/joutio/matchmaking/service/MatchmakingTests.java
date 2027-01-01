package com.joutio.matchmaking.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountSuspended;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.identifier.SuspensionIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.identity.valueobject.SuspensionReason;
import com.joutio.matchmaking.aggregate.Matchmaking;
import com.joutio.matchmaking.aggregate.QuickMatch;
import com.joutio.matchmaking.aggregate.Room;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.Availability;
import com.joutio.matchmaking.valueobject.MatchmakingStatus;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.matchmaking.valueobject.RoomStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.player.service.PlayerService;
import com.joutio.presence.event.VisitEvent.PlayerDisconnected;
import com.joutio.presence.event.VisitEvent.PlayerWentOffline;
import com.joutio.presence.identifier.VisitIdentifier;
import com.joutio.presence.service.VisitService;
import com.joutio.shared.problem.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.event.TopicEvent.TopicDeleted;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.moments.MinuteHasPassed;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class MatchmakingTests {

    @Autowired RoomService rooms;
    @Autowired ChallengeService challenges;
    @Autowired MatchmakingService matchmakings;
    @Autowired QuickMatchService quickMatches;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired GameService games;
    @Autowired JdbcClient jdbc;
    @Autowired BlockService blocks;
    @Autowired ApplicationEventPublisher events;
    @Autowired TransactionTemplate transactions;
    @MockitoSpyBean VisitService presence;
    PlayerIdentifier ada;
    PlayerIdentifier bob;
    TopicIdentifier topic;

    @BeforeEach
    void playersAndTopic() {
        doReturn(true).when(presence).online(any());
        ada = player();
        bob = player();
        topic = topic(7);
    }

    PlayerIdentifier player() {
        AccountIdentifier id = new AccountIdentifier(UUID.randomUUID());
        accounts.register(id, new Email(id.id() + "@test.fr"), null);
        PlayerIdentifier player = new PlayerIdentifier(id.id());
        await().until(() -> players.find(player).isPresent());
        return player;
    }

    TopicIdentifier topic(int questions) {
        TopicIdentifier id = new TopicIdentifier(UUID.randomUUID());
        jdbc.sql("insert into topic (id, creator, category, search_text, official, closed, updated_by, status, plays, created_at, updated_at, version) values (?, ?, 'HISTORY', '', false, false, gen_random_uuid(), 'PUBLISHED', 0, now(), now(), 0)").params(id.id(), id.id()).update();
        jdbc.sql("insert into topic_names (topic_id, language, name) values (?, 'FR', 'Histoire')").param(id.id()).update();
        IntStream.range(0, questions).forEach(it -> {
            UUID question = UUID.randomUUID();
            jdbc.sql("insert into question (id, topic, creator, correct, status, answers, correct_answers, open_reports, search_text, translated, created_at, updated_at, updated_by, version) values (?, ?, ?, 'A', 'APPROVED', 0, 0, 0, 'q', false, now(), now(), ?, 0)").params(question, id.id(), id.id(), id.id()).update();
            jdbc.sql("insert into question_wordings (question_id, language, text, a, b, c, d) values (?, 'FR', 'Q', 'a', 'b', 'c', 'd')").param(question).update();
        });
        return id;
    }

    MatchmakingIdentifier searching(PlayerIdentifier player, TopicIdentifier on) {
        MatchmakingIdentifier search = matchmakings.create(player, on);
        matchmakings.start(search, player);
        return search;
    }

    Room room(RoomIdentifier id) {
        return rooms.find(id).orElseThrow();
    }

    RoomIdentifier accepted() {
        var challenge = challenges.issue(ada, bob, topic, null);
        challenges.accept(challenge, bob);
        challenges.accept(challenge, bob);
        return rooms.waiting(ada).getFirst().getId();
    }

    /** L'heure de la partie est venue : ce que fait l'horloge, sans l'attendre. */
    void start(RoomIdentifier id) {
        jdbc.sql("update room set starts_at = now() - interval '1 second' where id = ? and starts_at is not null").param(id.id()).update();
        rooms.start(id);
    }

    static void refused(ThrowingCallable action, int status, String code) {
        assertThatThrownBy(action).isInstanceOfSatisfying(Problem.class, it -> {
            assertThat(it.getStatusCode().value()).isEqualTo(status);
            assertThat(it.getBody().getType()).hasToString("urn:joutio:" + code);
        });
    }

    void publish(Object event) {
        transactions.executeWithoutResult(status -> events.publishEvent(event));
    }

    void awaitReactions() {
        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Integer.class).single() == 0);
    }

    void wentOffline(PlayerIdentifier player) {
        publish(new PlayerWentOffline(new VisitIdentifier(UUID.randomUUID()), player, Instant.now()));
        awaitReactions();
    }

    @Test
    void enteringTwiceChangesNothing() {
        RoomIdentifier id = accepted();
        rooms.enter(id, ada);
        long version = room(id).getVersion();
        rooms.enter(id, ada);
        assertThat(room(id).getVersion()).isEqualTo(version);
    }

    @Test
    void aPlayerWhoLostTheConnectionLeavesTheRoom() {
        RoomIdentifier id = accepted();
        rooms.enter(id, ada);
        doReturn(false).when(presence).online(ada);
        wentOffline(ada);
        assertThat(room(id).present(ada)).isFalse();
    }

    @Test
    void aPlayerWhoLostTheConnectionStopsSearching() {
        MatchmakingIdentifier search = searching(ada, topic);
        MatchmakingIdentifier prepared = matchmakings.create(ada, topic);
        wentOffline(ada);
        assertThat(matchmakings.find(search).orElseThrow().getStatus()).isEqualTo(MatchmakingStatus.SEARCHING);
        doReturn(false).when(presence).online(ada);
        wentOffline(ada);
        assertThat(List.of(search, prepared)).extracting(it -> matchmakings.find(it).orElseThrow().getStatus()).containsOnly(MatchmakingStatus.CANCELLED);
        MatchmakingIdentifier other = searching(bob, topic);
        assertThat(matchmakings.find(other).orElseThrow().getStatus()).isEqualTo(MatchmakingStatus.SEARCHING);
        matchmakings.cancel(other, bob);
    }

    @Test
    void onlyThePlayersWhoEnteredAreInTheRoom() {
        RoomIdentifier id = accepted();
        assertThat(rooms.present(List.of(ada, bob))).isEmpty();
        rooms.enter(id, ada);
        assertThat(rooms.present(List.of(ada, bob))).containsExactly(ada);
        assertThat(rooms.present(List.of())).isEmpty();
    }

    @Test
    void aPlayerWhoCameBackStaysInTheRoom() {
        RoomIdentifier id = accepted();
        rooms.enter(id, ada);
        wentOffline(ada);
        assertThat(room(id).present(ada)).isTrue();
    }

    @Test
    void aPlayerIsNeverMatchedTwice() {
        for (int i = 0; i < 10; i++) {
            topic = topic(7);
            PlayerIdentifier eve = player();
            List<MatchmakingIdentifier> all = Stream.of(ada, bob, eve).map(it -> CompletableFuture.supplyAsync(() -> searching(it, topic))).toList()
                    .stream().map(CompletableFuture::join).toList();
            await().atMost(Duration.ofSeconds(4)).until(() -> all.stream().filter(it -> matchmakings.find(it).orElseThrow().getStatus() == MatchmakingStatus.COMPLETED).count() == 2);
            assertThat(jdbc.sql("select count(*) from room where topic = ?").param(topic.id()).query(Integer.class).single()).isEqualTo(1);
            all.forEach(it -> matchmakings.cancel(it, matchmakings.find(it).orElseThrow().getPlayer().getId()));
        }
    }

    @Test
    void theClosestRatingThenTheOldestSearchIsTheOpponent() {
        PlayerIdentifier farther = player();
        PlayerIdentifier younger = player();
        PlayerIdentifier outOfReach = player();
        rate(farther, 250);
        rate(outOfReach, 651);
        forbid(farther, bob);
        forbid(farther, younger);
        forbid(bob, younger);
        MatchmakingIdentifier excluded = searching(outOfReach, topic);
        MatchmakingIdentifier oldest = searching(farther, topic);
        searching(bob, topic);
        searching(younger, topic);
        searching(ada, topic);
        assertThat(jdbc.sql("select opponent from matchmaking where player = ? and topic = ?").params(ada.id(), topic.id()).query(UUID.class).single()).isEqualTo(bob.id());
        assertThat(List.of(excluded, oldest)).extracting(it -> matchmakings.find(it).orElseThrow().getStatus()).containsOnly(MatchmakingStatus.SEARCHING);
        jdbc.sql("update matchmaking set status = 'CANCELLED' where status = 'SEARCHING' and topic = ?").param(topic.id()).update();
    }

    /** Une recherche au hasard voit celles des autres tests. */
    void nobodySearches() {
        jdbc.sql("update matchmaking set status = 'CANCELLED' where status = 'SEARCHING'").update();
        jdbc.sql("update quick_match set ended_at = now() where ended_at is null").update();
    }

    @Test
    void aChosenSearchOpensTheirRoomAtOnceWhateverTheRatings() {
        rate(bob, 1900);
        MatchmakingIdentifier search = searching(ada, topic);
        RoomIdentifier chosen = matchmakings.choose(search, bob);
        assertThat(room(chosen).players()).containsExactlyInAnyOrder(ada, bob);
        assertThat(room(chosen).getTopic().pointsTo(topic)).isTrue();
        assertThat(matchmakings.find(search).orElseThrow().getRoom().pointsTo(chosen)).isTrue();
        assertThat(matchmakings.choose(search, bob)).isEqualTo(chosen);
    }

    @Test
    void onlyOneOfTwoSimultaneousChoicesGetsTheSearch() {
        for (int i = 0; i < 10; i++) {
            MatchmakingIdentifier search = searching(ada, topic);
            List<Object> answers = Stream.of(bob, player()).map(it -> CompletableFuture.supplyAsync(() -> {
                try {
                    return (Object) matchmakings.choose(search, it);
                } catch (Problem refusal) {
                    return refusal.getBody().getType().toString();
                }
            })).toList().stream().map(CompletableFuture::join).toList();
            assertThat(answers).hasAtLeastOneElementOfType(RoomIdentifier.class).contains("urn:joutio:matchmaking:opponentAlreadyFound");
        }
    }

    @Test
    void aSearchThatEndedOrIsNotOursToChooseIsRefused() {
        MatchmakingIdentifier search = searching(ada, topic);
        refused(() -> matchmakings.choose(search, ada), 400, "matchmaking:own");
        players.updateLanguage(bob, Language.EN);
        refused(() -> matchmakings.choose(search, bob), 400, "topic:unavailable");
        PlayerIdentifier blocked = player();
        forbid(ada, blocked);
        refused(() -> matchmakings.choose(search, blocked), 404, "matchmaking:notFound");
        matchmakings.cancel(search, ada);
        refused(() -> matchmakings.choose(search, player()), 409, "matchmaking:ended");
    }

    @Test
    void theOpenSearchesExcludeOneselfTheBlockedAndTheTopicsOneCannotPlay() {
        nobodySearches();
        PlayerIdentifier near = player();
        PlayerIdentifier far = player();
        PlayerIdentifier blocked = player();
        PlayerIdentifier foreign = player();
        rate(far, 1500);
        rate(near, 700);
        forbid(blocked, ada);
        players.updateLanguage(foreign, Language.EN);
        MatchmakingIdentifier second = searching(far, topic);
        MatchmakingIdentifier first = searching(near, topic(7));
        searching(blocked, topic(7));
        searching(foreign, topic(7));
        searching(ada, topic(7));
        assertThat(matchmakings.open(ada, 20)).extracting(Matchmaking::getId).containsExactly(first, second);
        assertThat(matchmakings.open(ada, 1)).extracting(Matchmaking::getId).containsExactly(first);
        nobodySearches();
        assertThat(matchmakings.waiting()).isZero();
    }

    Matchmaking found(MatchmakingIdentifier id) {
        return matchmakings.find(id).orElseThrow();
    }

    QuickMatch found(QuickMatchIdentifier id) {
        return quickMatches.find(id).orElseThrow();
    }

    @Test
    void twoQuickMatchesWaitToBeJoined() {
        nobodySearches();
        QuickMatchIdentifier one = quickMatches.open(ada, topic);
        QuickMatchIdentifier other = quickMatches.open(bob, null);
        assertThat(List.of(one, other)).allMatch(it -> found(it).open());
        assertThat(quickMatches.joinable(ada, 20)).extracting(QuickMatch::getId).containsExactly(other);
        assertThat(matchmakings.waiting()).isEqualTo(2);
        RoomIdentifier room = quickMatches.join(other, ada);
        assertThat(room(room).players()).containsExactlyInAnyOrder(ada, bob);
        assertThat(found(other).getRoom().pointsTo(room)).isTrue();
        assertThat(found(other).getTopic()).isNotNull();
        assertThat(quickMatches.join(other, ada)).isEqualTo(room);
        refused(() -> quickMatches.join(other, player()), 409, "quickMatch:alreadyJoined");
        assertThat(found(one).open()).isFalse();
        assertThat(quickMatches.of(ada)).isEmpty();
        assertThat(matchmakings.waiting()).isZero();
    }

    @Test
    void aQuickMatchThatIsNotOursToJoinIsRefused() {
        nobodySearches();
        QuickMatchIdentifier quickMatch = quickMatches.open(ada, topic);
        refused(() -> quickMatches.join(quickMatch, ada), 400, "quickMatch:own");
        PlayerIdentifier blocked = player();
        forbid(ada, blocked);
        refused(() -> quickMatches.join(quickMatch, blocked), 404, "quickMatch:notFound");
        assertThat(quickMatches.joinable(blocked, 20)).isEmpty();
        quickMatches.close(ada);
        refused(() -> quickMatches.join(quickMatch, bob), 409, "quickMatch:unavailable");
    }

    @Test
    void aSearchMeetsAQuickMatchOnItsTopicOrAtRandom() {
        nobodySearches();
        QuickMatchIdentifier elsewhere = quickMatches.open(ada, topic(7));
        QuickMatchIdentifier random = quickMatches.open(bob, null);
        MatchmakingIdentifier search = searching(player(), topic);
        assertThat(found(elsewhere).open()).isTrue();
        assertThat(found(search).getOpponent().pointsTo(bob)).isTrue();
        assertThat(found(random).getTopic().pointsTo(topic)).isTrue();
        assertThat(found(random).getRoom()).isEqualTo(found(search).getRoom());
    }

    @Test
    void aSearchOutOfRatingRangeDoesNotMeetAQuickMatch() {
        nobodySearches();
        rate(ada, 1900);
        quickMatches.open(ada, topic);
        assertThat(found(searching(bob, topic)).getStatus()).isEqualTo(MatchmakingStatus.SEARCHING);
    }

    @Test
    void aQuickMatchChangesTopicWithoutOpeningAgain() {
        nobodySearches();
        QuickMatchIdentifier quickMatch = quickMatches.open(ada, topic);
        assertThat(quickMatches.open(ada, null)).isEqualTo(quickMatch);
        assertThat(found(quickMatch).getTopic()).isNull();
        TopicIdentifier other = topic(7);
        assertThat(quickMatches.open(ada, other)).isEqualTo(quickMatch);
        assertThat(found(quickMatch).getTopic().pointsTo(other)).isTrue();
    }

    @Test
    void aBusyPlayerIsNeitherShownNorMatchedUntilFree() {
        nobodySearches();
        QuickMatchIdentifier quickMatch = quickMatches.open(ada, topic);
        quickMatches.become(ada, Availability.BUSY);
        assertThat(quickMatches.joinable(bob, 20)).isEmpty();
        assertThat(matchmakings.waiting()).isZero();
        refused(() -> quickMatches.join(quickMatch, bob), 409, "quickMatch:unavailable");
        quickMatches.become(bob, Availability.PRESENT);
        MatchmakingIdentifier search = searching(bob, topic);
        assertThat(found(search).getStatus()).isEqualTo(MatchmakingStatus.SEARCHING);
        assertThat(found(quickMatch).getAnswerBefore()).isNull();
        rate(ada, 1210);
        quickMatches.become(ada, Availability.PRESENT);
        assertThat(found(quickMatch).getRating()).isEqualTo(1210);
        rate(ada, 1200);
    }

    @Test
    void anAbsentPlayerIsCalledOnceAndMeetsTheSearchOnReturning() {
        nobodySearches();
        QuickMatchIdentifier quickMatch = quickMatches.open(ada, null);
        quickMatches.become(ada, Availability.AWAY);
        assertThat(quickMatches.joinable(bob, 20)).isEmpty();
        MatchmakingIdentifier search = searching(bob, topic);
        Instant answerBefore = found(quickMatch).getAnswerBefore();
        assertThat(answerBefore).isNotNull();
        searching(player(), topic(7));
        assertThat(found(quickMatch).getAnswerBefore()).isEqualTo(answerBefore);
        quickMatches.become(ada, Availability.PRESENT);
        assertThat(found(quickMatch).getAnswerBefore()).isNull();
        matchmakings.advance(search);
        assertThat(found(search).getOpponent().pointsTo(ada)).isTrue();
    }

    @Test
    void aCallWithoutAnswerClosesTheQuickMatch() {
        nobodySearches();
        QuickMatchIdentifier called = quickMatches.open(ada, topic);
        quickMatches.become(ada, Availability.AWAY);
        QuickMatchIdentifier forgotten = quickMatches.open(player(), topic(7));
        quickMatches.become(found(forgotten).getPlayer().getId(), Availability.AWAY);
        quickMatches.open(bob, topic);
        assertThat(found(called).getAnswerBefore()).isNotNull();
        jdbc.sql("update quick_match set answer_before = now() - interval '1 second' where id = ?").param(called.id()).update();
        events.publishEvent(MinuteHasPassed.of(LocalDateTime.now()));
        assertThat(found(called).open()).isFalse();
        assertThat(found(forgotten).open()).isTrue();
    }

    @Test
    void searchingClosesTheQuickMatchAndLeavingTheAppKeepsIt() {
        nobodySearches();
        QuickMatchIdentifier quickMatch = quickMatches.open(ada, topic);
        searching(ada, topic);
        assertThat(found(quickMatch).open()).isFalse();
        QuickMatchIdentifier kept = quickMatches.open(bob, topic(7));
        doReturn(false).when(presence).online(bob);
        quickMatches.on(new PlayerDisconnected(new VisitIdentifier(UUID.randomUUID()), bob));
        await().atMost(Duration.ofSeconds(3)).until(() -> found(kept).getAvailability() == Availability.AWAY);
        assertThat(found(kept).open()).isTrue();
    }

    @Test
    void aPlayerOpeningOnTwoDevicesAtOnceHasOneQuickMatch() {
        for (int i = 0; i < 10; i++) {
            List<QuickMatchIdentifier> both = Stream.of(1, 2).map(it -> CompletableFuture.supplyAsync(() -> quickMatches.open(ada, topic))).toList()
                    .stream().map(CompletableFuture::join).toList();
            assertThat(both.getFirst()).isEqualTo(both.getLast());
            quickMatches.close(ada);
            quickMatches.close(ada);
            assertThat(found(both.getFirst()).open()).isFalse();
        }
    }

    @Test
    void twoPlayersJoiningEachOtherShareOneRoom() {
        nobodySearches();
        for (int i = 0; i < 10; i++) {
            QuickMatchIdentifier adas = quickMatches.open(ada, topic);
            QuickMatchIdentifier bobs = quickMatches.open(bob, topic);
            List<Object> answers = Stream.<java.util.function.Supplier<RoomIdentifier>>of(() -> quickMatches.join(bobs, ada), () -> quickMatches.join(adas, bob))
                    .map(it -> CompletableFuture.supplyAsync(() -> {
                        try {
                            return (Object) it.get();
                        } catch (Problem refusal) {
                            return refusal.getBody().getType().toString();
                        }
                    })).toList().stream().map(CompletableFuture::join).toList();
            assertThat(answers).filteredOn(RoomIdentifier.class::isInstance).hasSize(1);
            assertThat(answers).contains("urn:joutio:quickMatch:unavailable");
        }
    }

    @Test
    void twoRandomSearchesMeetOnATopicTheyCanBothPlay() {
        nobodySearches();
        MatchmakingIdentifier one = searching(ada, null);
        MatchmakingIdentifier other = searching(bob, null);
        assertThat(matchmakings.find(one).orElseThrow().getStatus()).isEqualTo(MatchmakingStatus.COMPLETED);
        RoomIdentifier shared = matchmakings.find(other).orElseThrow().getRoom().getId();
        TopicIdentifier drawn = room(shared).getTopic().getId();
        assertThat(jdbc.sql("select count(*) from question where topic = ? and status = 'APPROVED'").param(drawn.id()).query(Integer.class).single()).isGreaterThanOrEqualTo(7);
        assertThat(matchmakings.find(one).orElseThrow().getTopic().pointsTo(drawn)).isTrue();
    }

    @Test
    void aRandomSearchTakesTheTopicOfTheOneItMeets() {
        nobodySearches();
        searching(ada, topic);
        MatchmakingIdentifier random = searching(bob, null);
        assertThat(matchmakings.find(random).orElseThrow().getTopic().pointsTo(topic)).isTrue();
        PlayerIdentifier eve = player();
        MatchmakingIdentifier waiting = searching(eve, null);
        searching(player(), topic);
        assertThat(matchmakings.find(waiting).orElseThrow().getTopic().pointsTo(topic)).isTrue();
    }

    void forbid(PlayerIdentifier blocker, PlayerIdentifier blocked) {
        jdbc.sql("insert into block (id, blocker, blocked, since) values (?, ?, ?, now())").params(UUID.randomUUID(), blocker.id(), blocked.id()).update();
    }

    void rate(PlayerIdentifier player, int rating) {
        jdbc.sql("insert into player_rating (id, player, rating, peak_rating, rated_games, version) values (?, ?, ?, ?, 0, 0) on conflict (player) do update set rating = excluded.rating")
                .params(UUID.randomUUID(), player.id(), rating, rating).update();
    }

    @Test
    void anOpponentWhoseLanguageTheTopicDoesNotCoverIsSkipped() {
        players.updateLanguage(bob, Language.EN);
        MatchmakingIdentifier one = searching(ada, topic);
        MatchmakingIdentifier other = searching(bob, topic);
        assertThat(List.of(one, other)).extracting(it -> matchmakings.find(it).orElseThrow().getStatus()).containsOnly(MatchmakingStatus.SEARCHING);
        matchmakings.cancel(one, ada);
        matchmakings.cancel(other, bob);
    }

    @Test
    void blockingClosesTheRoomsAndChallengesBetweenThem() {
        RoomIdentifier theirs = accepted();
        RoomIdentifier other = rooms.share(ada, topic);
        var sent = challenges.issue(ada, bob, topic, null);
        topic = topic(7);
        var received = challenges.issue(bob, ada, topic, null);
        blocks.block(bob, ada);
        await().atMost(Duration.ofSeconds(5)).until(() -> challenges.pending(ada).isEmpty());
        awaitReactions();
        assertThat(room(theirs).getStatus()).isEqualTo(RoomStatus.CANCELLED);
        assertThat(room(other).getStatus()).isEqualTo(RoomStatus.WAITING_PLAYERS);
        assertThat(List.of(sent, received)).extracting(this::status).containsOnly("CANCELLED");
    }

    String status(ChallengeIdentifier id) {
        return jdbc.sql("select status from challenge where id = ?").param(id.id()).query(String.class).single();
    }

    @Test
    void aDeletedTopicClosesItsRoomsChallengesAndSearches() {
        RoomIdentifier invited = accepted();
        RoomIdentifier shared = rooms.share(ada, topic);
        var challenge = challenges.issue(bob, ada, topic, null);
        MatchmakingIdentifier search = searching(ada, topic);
        TopicIdentifier deleted = topic;
        topic = topic(7);
        RoomIdentifier elsewhere = rooms.share(ada, topic);
        var other = challenges.issue(ada, bob, topic, null);
        publish(new TopicDeleted(deleted, List.of()));
        awaitReactions();
        assertThat(List.of(invited, shared)).extracting(it -> room(it).getStatus()).containsOnly(RoomStatus.CANCELLED);
        assertThat(status(challenge)).isEqualTo("CANCELLED");
        assertThat(matchmakings.find(search).orElseThrow().getStatus()).isEqualTo(MatchmakingStatus.CANCELLED);
        assertThat(room(elsewhere).getStatus()).isEqualTo(RoomStatus.WAITING_PLAYERS);
        assertThat(status(other)).isEqualTo("PENDING");
    }

    @Test
    void aDeletedAccountClosesEverythingItOpened() {
        RoomIdentifier invited = accepted();
        RoomIdentifier shared = rooms.share(ada, topic);
        var challenge = challenges.issue(bob, ada, topic, null);
        MatchmakingIdentifier search = searching(ada, topic);
        publish(new AccountDeleted(new AccountIdentifier(ada.id())));
        awaitReactions();
        assertThat(List.of(invited, shared)).extracting(it -> room(it).getStatus()).containsOnly(RoomStatus.CANCELLED);
        assertThat(status(challenge)).isEqualTo("CANCELLED");
        assertThat(matchmakings.find(search).orElseThrow().getStatus()).isEqualTo(MatchmakingStatus.CANCELLED);
    }

    @Test
    void aSuspendedAccountLosesItsChallengesAndRooms() {
        RoomIdentifier invited = accepted();
        RoomIdentifier shared = rooms.share(ada, topic);
        var received = challenges.issue(bob, ada, topic, null);
        publish(new AccountSuspended(new AccountIdentifier(ada.id()), new SuspensionIdentifier(UUID.randomUUID()), Instant.now()));
        awaitReactions();
        assertThat(List.of(invited, shared)).extracting(it -> room(it).getStatus()).containsOnly(RoomStatus.CANCELLED);
        assertThat(status(received)).isEqualTo("CANCELLED");
    }

    @Test
    void aRematchExpiresAfterTenSeconds() {
        RoomIdentifier training = rooms.train(ada, topic, BotDifficulty.NORMAL);
        rooms.enter(training, ada);
        start(training);
        RoomIdentifier id = accepted();
        rooms.enter(id, ada);
        rooms.enter(id, bob);
        start(id);
        var rematch = challenges.issue(ada, bob, topic, room(id).getGame().getId());
        Instant issuedAt = Instant.now();
        await().atMost(Duration.ofSeconds(14)).until(() -> status(rematch).equals("EXPIRED"));
        assertThat(Duration.between(issuedAt, Instant.now())).isGreaterThan(Duration.ofSeconds(9));
    }

    @Test
    void acceptingACancelledChallengeOpensNoRoom() {
        var challenge = challenges.issue(ada, bob, topic, null);
        challenges.cancel(challenge, ada);
        refused(() -> challenges.accept(challenge, bob), 409, "challenge:notPending");
        assertThat(rooms.waiting(bob)).isEmpty();
        for (int i = 0; i < 10; i++) {
            var raced = challenges.issue(ada, bob, topic, null);
            int before = rooms.waiting(bob).size();
            Stream.<Runnable>of(() -> challenges.accept(raced, bob), () -> challenges.cancel(raced, ada))
                    .map(it -> CompletableFuture.runAsync(it).exceptionally(refusal -> null)).toList().forEach(CompletableFuture::join);
            assertThat(rooms.waiting(bob)).hasSize(before + (status(raced).equals("ROOM_OPENED") ? 1 : 0));
        }
    }

    @Test
    void anOverdueChallengeThatCannotExpireDoesNotHoldTheOthers() {
        var stuck = challenges.issue(ada, bob, topic, null);
        topic = topic(7);
        var other = challenges.issue(ada, bob, topic, null);
        breaking("challenge", stuck.id(), () -> {
            jdbc.sql("update challenge set expires_at = now() - interval '1 second' where id in (?, ?)").params(stuck.id(), other.id()).update();
            await().atMost(Duration.ofSeconds(5)).until(() -> status(other).equals("EXPIRED"));
        });
    }

    @Test
    void anOverdueRoomThatCannotExpireDoesNotHoldTheOthers() {
        RoomIdentifier stuck = rooms.share(ada, topic);
        topic = topic(7);
        RoomIdentifier other = rooms.share(ada, topic);
        breaking("room", stuck.id(), () -> {
            jdbc.sql("update room set expires_at = now() - interval '1 second' where id in (?, ?)").params(stuck.id(), other.id()).update();
            try {
                events.publishEvent(MinuteHasPassed.of(LocalDateTime.now()));
            } catch (RuntimeException broken) {
                // Ce qui compte : l'autre salon.
            }
            await().atMost(Duration.ofSeconds(5)).until(() -> room(other).getStatus() == RoomStatus.EXPIRED);
        });
    }

    @Test
    void anEndedRoomAndSearchAreErasedWithTheirCopyOfTheTopic() {
        RoomIdentifier room = rooms.share(ada, topic);
        rooms.cancel(room, ada);
        MatchmakingIdentifier search = searching(bob, topic);
        matchmakings.cancel(search, bob);
        jdbc.sql("update room set ended_at = now() - interval '3 minutes' where id = ?").param(room.id()).update();
        jdbc.sql("update matchmaking set ended_at = now() - interval '3 minutes' where id = ?").param(search.id()).update();

        events.publishEvent(MinuteHasPassed.of(LocalDateTime.now()));

        assertThat(rooms.find(room)).isEmpty();
        assertThat(matchmakings.find(search)).isEmpty();
        assertThat(jdbc.sql("select count(*) from room_topic_names where room_id = ?").param(room.id()).query(Integer.class).single()).isZero();
    }

    /** Toute écriture de cette ligne échoue le temps du test. */
    void breaking(String table, UUID id, Runnable test) {
        jdbc.sql("create or replace function broken_row() returns trigger as $$ begin raise exception 'broken'; end $$ language plpgsql").update();
        jdbc.sql("create trigger broken before update on " + table + " for each row when (old.id = '" + id + "' and new.status <> old.status) execute function broken_row()").update();
        try {
            test.run();
        } finally {
            jdbc.sql("drop trigger broken on " + table).update();
        }
    }

    @Test
    void anImpossibleChallengeIsRefusedWithItsCode() {
        PlayerIdentifier nobody = new PlayerIdentifier(UUID.randomUUID());
        PlayerIdentifier gone = player();
        jdbc.sql("delete from player where id = ?").param(gone.id()).update();
        PlayerIdentifier banned = player();
        accounts.suspend(new AccountIdentifier(banned.id()), SuspensionReason.SPAM, null, null, AccountIdentifier.SYSTEM);
        refused(() -> challenges.issue(ada, ada, topic, null), 400, "challenge:self");
        refused(() -> challenges.issue(ada, nobody, topic, null), 404, "player:notFound");
        refused(() -> challenges.issue(ada, gone, topic, null), 400, "challenge:opponentDeleted");
        refused(() -> challenges.issue(ada, banned, topic, null), 409, "challenge:opponentSuspended");
        refused(() -> challenges.issue(ada, bob, new TopicIdentifier(UUID.randomUUID()), null), 400, "topic:unavailable");
        refused(() -> challenges.issue(ada, bob, topic, new GameIdentifier(UUID.randomUUID())), 404, "game:notFound");
        refused(() -> challenges.accept(new ChallengeIdentifier(UUID.randomUUID()), ada), 404, "challenge:notFound");
        blocks.block(bob, ada);
        refused(() -> challenges.issue(ada, bob, topic, null), 403, "player:unavailable");
    }

    @Test
    void aRematchNeedsTheTwoHumansOfTheGame() {
        PlayerIdentifier eve = player();
        RoomIdentifier id = accepted();
        rooms.enter(id, ada);
        rooms.enter(id, bob);
        start(id);
        GameIdentifier game = room(id).getGame().getId();
        refused(() -> challenges.issue(eve, ada, topic, game), 403, "challenge:rematchNotAllowed");
        refused(() -> challenges.issue(ada, eve, topic, game), 400, "challenge:invalidRematch");
        RoomIdentifier training = rooms.train(ada, topic, BotDifficulty.NORMAL);
        rooms.enter(training, ada);
        start(training);
        refused(() -> challenges.issue(ada, bob, topic, room(training).getGame().getId()), 400, "challenge:invalidRematch");
        challenges.accept(challenges.issue(ada, bob, topic, game), bob);
        assertThat(rooms.waiting(bob)).extracting(Room::getOrigin).containsExactly(RoomOrigin.REMATCH);
    }

    @Test
    void theQuotaFollowsThePlan() {
        List<TopicIdentifier> topics = IntStream.range(0, 6).mapToObj(it -> topic(7)).toList();
        topics.subList(0, 5).forEach(it -> {
            challenges.issue(ada, bob, it, null);
            rooms.share(ada, it);
            rooms.train(ada, it, BotDifficulty.NORMAL);
        });
        TopicIdentifier sixth = topics.getLast();
        refused(() -> challenges.issue(ada, bob, sixth, null), 429, "challenge:quotaExceeded");
        refused(() -> rooms.share(ada, sixth), 429, "room:quotaExceeded");
        refused(() -> rooms.train(ada, sixth, BotDifficulty.NORMAL), 429, "room:quotaExceeded");
        refused(() -> rooms.share(ada, topics.getFirst()), 409, "room:alreadyOpenOnTopic");
        challenges.issue(bob, ada, sixth, null);
        accounts.grantPremium(new AccountIdentifier(ada.id()), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
        topic = topic(7);
        challenges.issue(ada, bob, topic, null);
        rooms.share(ada, topic);
        refused(() -> rooms.train(ada, sixth, BotDifficulty.NORMAL), 429, "room:quotaExceeded");
    }

    @Test
    void anImpossibleEntryOrSearchIsRefusedWithItsCode() {
        RoomIdentifier unknown = new RoomIdentifier(UUID.randomUUID());
        refused(() -> rooms.enter(unknown, ada), 404, "room:notFound");
        rooms.leave(unknown, ada);
        refused(() -> rooms.share(ada, new TopicIdentifier(UUID.randomUUID())), 400, "topic:unavailable");
        RoomIdentifier shared = rooms.share(ada, topic);
        RoomIdentifier invited = accepted();
        blocks.between(ada, bob);
        jdbc.sql("insert into block (id, blocker, blocked, since) values (?, ?, ?, now())").params(UUID.randomUUID(), ada.id(), bob.id()).update();
        refused(() -> rooms.enter(shared, bob), 403, "player:unavailable");
        refused(() -> matchmakings.create(ada, new TopicIdentifier(UUID.randomUUID())), 400, "topic:unavailable");
        refused(() -> matchmakings.cancel(new MatchmakingIdentifier(UUID.randomUUID()), ada), 404, "matchmaking:notFound");
        MatchmakingIdentifier search = searching(ada, topic);
        refused(() -> matchmakings.cancel(search, bob), 400, "matchmaking:playerNotInMatchmaking");
        jdbc.sql("update topic set status = 'DRAFT' where id = ?").param(topic.id()).update();
        refused(() -> rooms.enter(invited, ada), 400, "topic:unavailable");
    }

    @Test
    void theGameStartsByItselfOnceBothPlayersAreThere() {
        RoomIdentifier id = accepted();
        rooms.enter(id, ada);
        rooms.enter(id, ada);
        assertThat(room(id).getStatus()).isEqualTo(RoomStatus.WAITING_PLAYERS);
        rooms.enter(id, bob);
        assertThat(room(id).getStatus()).isEqualTo(RoomStatus.WAITING_PLAYERS);
        await().atMost(Duration.ofSeconds(8)).until(() -> room(id).getStatus() == RoomStatus.COMPLETED);
        assertThat(games.inProgress(ada)).extracting(it -> it.getId()).containsExactly(room(id).getGame().getId());
    }

    @Test
    void aThirdPlayerCannotEnterARoomWhoseGameStarted() {
        RoomIdentifier id = rooms.share(ada, topic);
        rooms.enter(id, ada);
        rooms.enter(id, bob);
        start(id);
        PlayerIdentifier eve = player();
        refused(() -> rooms.enter(id, eve), 400, "room:alreadyFull");
        rooms.enter(id, ada);
        rooms.enter(id, bob);
        assertThat(room(id).getStatus()).isEqualTo(RoomStatus.COMPLETED);
    }

    @Test
    void leavingBeforeTheStartKeepsTheRoomWaiting() {
        RoomIdentifier id = accepted();
        rooms.enter(id, ada);
        rooms.enter(id, bob);
        rooms.leave(id, bob);
        start(id);
        assertThat(room(id).getStatus()).isEqualTo(RoomStatus.WAITING_PLAYERS);
        assertThat(games.inProgress(ada)).isEmpty();
    }

    @Test
    void theSeatFreedInASharedRoomGoesToTheNextPlayer() {
        PlayerIdentifier eve = player();
        RoomIdentifier id = rooms.share(ada, topic);
        rooms.enter(id, bob);
        rooms.leave(id, bob);
        rooms.enter(id, eve);
        assertThat(room(id).players()).containsExactly(ada, eve);
    }

    @Test
    void twoPlayersEnteringTogetherStartOneGameEvenOnTwoServers() {
        for (int i = 0; i < 20; i++) {
            RoomIdentifier id = accepted();
            Stream.of(ada, bob).map(it -> CompletableFuture.runAsync(() -> rooms.enter(id, it))).toList().forEach(CompletableFuture::join);
            assertThat(room(id).getStartsAt()).isNotNull();
            Stream.of(1, 2).map(it -> CompletableFuture.runAsync(() -> start(id))).toList().forEach(CompletableFuture::join);
            assertThat(room(id).getStatus()).isEqualTo(RoomStatus.COMPLETED);
            assertThat(games.inProgress(ada)).hasSize(i + 1);
        }
    }

    @Test
    void theOneWhoLeftDuringARestartDoesNotStartTheGame() {
        RoomIdentifier id = accepted();
        rooms.enter(id, ada);
        doReturn(false).when(presence).online(ada);
        rooms.enter(id, bob);
        assertThat(room(id).getStatus()).isEqualTo(RoomStatus.WAITING_PLAYERS);
        assertThat(room(id).present(ada)).isFalse();
    }

    @Test
    void aTopicWithoutSevenQuestionsFailsTheRoom() {
        topic = topic(6);
        RoomIdentifier id = rooms.train(ada, topic, BotDifficulty.NORMAL);
        rooms.enter(id, ada);
        start(id);
        assertThat(room(id).getStatus()).isEqualTo(RoomStatus.FAILED);
        assertThat(games.inProgress(ada)).isEmpty();
    }

    @Test
    void trainingStartsAsSoonAsThePlayerEnters() {
        RoomIdentifier id = rooms.train(ada, topic, BotDifficulty.NORMAL);
        rooms.enter(id, ada);
        await().atMost(Duration.ofSeconds(3)).until(() -> room(id).getStatus() == RoomStatus.COMPLETED);
    }

    @Test
    void twoSimultaneousChallengesKeepOnlyOne() {
        for (int i = 0; i < 10; i++) {
            topic = topic(0);
            List<CompletableFuture<Object>> both = Stream.of(List.of(ada, bob), List.of(bob, ada))
                    .map(it -> CompletableFuture.<Object>supplyAsync(() -> challenges.issue(it.getFirst(), it.getLast(), topic, null)).handle((id, refused) -> refused == null ? id : refused.getCause())).toList();
            assertThat(both.stream().map(CompletableFuture::join)).filteredOn(it -> it instanceof Problem).singleElement()
                    .satisfies(it -> assertThat(((Problem) it).getBody().getType()).hasToString("urn:joutio:challenge:alreadyPending"));
            challenges.pending(ada).forEach(it -> challenges.cancel(it.getId(), it.getIssuer().getId()));
        }
    }

    @Test
    void twoPlayersSearchingTogetherShareOneRoom() {
        for (int i = 0; i < 10; i++) {
            topic = topic(7);
            List<MatchmakingIdentifier> both = Stream.of(ada, bob).map(it -> CompletableFuture.supplyAsync(() -> searching(it, topic))).toList()
                    .stream().map(CompletableFuture::join).toList();
            await().atMost(Duration.ofSeconds(4)).untilAsserted(() -> assertThat(both).map(it -> matchmakings.find(it).orElseThrow())
                    .allMatch(it -> it.getStatus() == MatchmakingStatus.COMPLETED)
                    .extracting(it -> it.getRoom().getId()).containsOnly(matchmakings.find(both.getFirst()).orElseThrow().getRoom().getId()));
        }
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void twoSearchesAdvancingTogetherNeverDeadlock(CapturedOutput output) {
        forbid(ada, bob);
        MatchmakingIdentifier one = searching(ada, topic);
        MatchmakingIdentifier other = searching(bob, topic);
        jdbc.sql("delete from block where blocker = ?").param(ada.id()).update();
        jdbc.sql("create or replace function slow_row() returns trigger as $$ begin perform pg_sleep(0.5); return null; end $$ language plpgsql").update();
        jdbc.sql("create trigger slow after update on matchmaking for each row execute function slow_row()").update();
        try {
            Stream.of(one, other).map(it -> CompletableFuture.runAsync(() -> matchmakings.advance(it))).toList().forEach(CompletableFuture::join);
        } finally {
            jdbc.sql("drop trigger slow on matchmaking").update();
        }
        assertThat(List.of(one, other)).extracting(it -> matchmakings.find(it).orElseThrow().getStatus()).containsOnly(MatchmakingStatus.COMPLETED);
        assertThat(output).doesNotContain("deadlock detected");
    }

    @Test
    void aSearchThatHasNotStartedIsNeverAnOpponent() {
        MatchmakingIdentifier loading = matchmakings.create(ada, topic);
        MatchmakingIdentifier ready = searching(bob, topic);
        assertThat(matchmakings.find(ready).map(Matchmaking::getStatus)).contains(MatchmakingStatus.SEARCHING);
        matchmakings.start(loading, ada);
        assertThat(List.of(loading, ready)).extracting(it -> matchmakings.find(it).orElseThrow().getStatus()).containsOnly(MatchmakingStatus.COMPLETED);
    }

    @Test
    void aSearchNeverStartedIsAbandonedAfterAMinute() {
        MatchmakingIdentifier search = matchmakings.create(ada, topic);
        jdbc.sql("update matchmaking set created_at = now() - interval '2 minutes' where id = ?").param(search.id()).update();
        events.publishEvent(MinuteHasPassed.of(LocalDateTime.now()));
        assertThat(matchmakings.find(search).map(Matchmaking::getStatus)).contains(MatchmakingStatus.CANCELLED);
    }

    @Test
    void startingASearchIsRefusedForAnotherPlayerOrAWithdrawnTopic() {
        MatchmakingIdentifier search = matchmakings.create(ada, topic);
        refused(() -> matchmakings.start(search, bob), 400, "matchmaking:playerNotInMatchmaking");
        jdbc.sql("update topic set status = 'DRAFT' where id = ?").param(topic.id()).update();
        refused(() -> matchmakings.start(search, ada), 400, "topic:unavailable");
    }

    @Test
    void aBlockedPlayerIsNeverAnOpponent() {
        jdbc.sql("insert into block (id, blocker, blocked, since) values (?, ?, ?, now())").params(UUID.randomUUID(), bob.id(), ada.id()).update();
        MatchmakingIdentifier one = searching(ada, topic);
        searching(bob, topic);
        assertThat(matchmakings.find(one).map(Matchmaking::getStatus)).contains(MatchmakingStatus.SEARCHING);
        assertThatThrownBy(() -> challenges.issue(ada, bob, topic, null)).isInstanceOf(Problem.class);
    }
}
