package com.joutio.matchmaking.aggregate;

import static com.joutio.matchmaking.aggregate.ChallengeTests.refused;
import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.game.GameFixtures;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.BotDifficulty;
import com.joutio.matchmaking.valueobject.RoomOrigin;
import com.joutio.matchmaking.valueobject.RoomStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RoomTests {

    static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    final PlayerIdentifier ada = new PlayerIdentifier(UUID.randomUUID());
    final PlayerIdentifier bob = new PlayerIdentifier(UUID.randomUUID());
    final PlayerIdentifier eve = new PlayerIdentifier(UUID.randomUUID());
    final TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());
    final Room shared = new Room(GameFixtures.played(topic), RoomOrigin.SHARED, ada, null, null, NOW);
    final Room named = new Room(GameFixtures.played(topic), RoomOrigin.CHALLENGE, ada, bob, null, NOW);

    Room training() {
        return new Room(GameFixtures.played(topic), RoomOrigin.BOT, ada, new PlayerIdentifier(UUID.randomUUID()), BotDifficulty.NORMAL, NOW);
    }

    @Test
    void aMatchedRoomExpiresAfterTenSecondsUnlessBothPlayersCame() {
        Room alone = new Room(GameFixtures.played(topic), RoomOrigin.MATCHMAKING, ada, bob, null, NOW);
        Room joined = new Room(GameFixtures.played(topic), RoomOrigin.MATCHMAKING, ada, bob, null, NOW);
        alone.enter(ada);
        joined.enter(ada).enter(bob);
        assertThat(alone.expire(NOW.plusSeconds(9)).getStatus()).isEqualTo(RoomStatus.WAITING_PLAYERS);
        assertThat(alone.expire(NOW.plusSeconds(10)).getStatus()).isEqualTo(RoomStatus.EXPIRED);
        assertThat(joined.expire(NOW.plusSeconds(10)).getStatus()).isEqualTo(RoomStatus.WAITING_PLAYERS);
    }

    @Test
    void aNamedRoomRefusesAnOutsider() {
        refused(() -> named.enter(eve), 403, "room:notInvited");
    }

    @Test
    void aSharedRoomTakesTheFirstGuestAndRefusesAThird() {
        shared.enter(bob).leave(bob);
        refused(() -> shared.enter(eve), 400, "room:alreadyFull");
        assertThat(shared.enter(bob).present(bob)).isTrue();
    }

    @Test
    void aStartedGameStillRefusesAnOutsiderAndIgnoresItsPlayers() {
        GameIdentifier game = new GameIdentifier(UUID.randomUUID());
        shared.enter(ada).enter(bob).complete(game, NOW);
        named.enter(ada).enter(bob).complete(game, NOW);
        refused(() -> shared.enter(eve), 400, "room:alreadyFull");
        refused(() -> named.enter(eve), 403, "room:notInvited");
        shared.enter(ada).enter(bob);
        named.enter(ada).enter(bob);
        assertThat(shared.getStatus()).isEqualTo(RoomStatus.COMPLETED);
    }

    @Test
    void leavingKeepsTheSeatAndNeverFails() {
        named.leave(ada).leave(eve);
        named.enter(ada).leave(ada).leave(ada);
        assertThat(named.present(ada)).isFalse();
        assertThat(named.players()).containsExactly(ada, bob);
    }

    @Test
    void onlyAPresentPlayerCallsTheOtherOne() {
        refused(() -> named.remind(ada, NOW), 403, "room:reminderNotAllowed");
        refused(() -> named.remind(eve, NOW), 403, "room:reminderNotAllowed");
    }

    @Test
    void thereIsNobodyToCallWithoutAnAbsentHuman() {
        refused(() -> shared.enter(ada).remind(ada, NOW), 400, "room:reminderUnavailable");
        refused(() -> training().enter(ada).remind(ada, NOW), 400, "room:reminderUnavailable");
        named.enter(ada).enter(bob);
        refused(() -> named.remind(ada, NOW), 400, "room:reminderUnavailable");
    }

    @Test
    void eachPlayerCallsTheOtherEveryTenSeconds() {
        named.enter(ada).remind(ada, NOW);
        refused(() -> named.remind(ada, NOW.plusSeconds(9)), 400, "room:reminderCooldown");
        named.remind(ada, NOW.plusSeconds(10)).leave(ada);
        named.enter(bob).remind(bob, NOW.plusSeconds(11));
        assertThat(named.remindableAt(bob)).isEqualTo(NOW.plusSeconds(21));
    }

    @Test
    void eitherPlayerCancelsWhateverTheOrigin() {
        for (RoomOrigin origin : List.of(RoomOrigin.CHALLENGE, RoomOrigin.REMATCH, RoomOrigin.MATCHMAKING)) {
            for (PlayerIdentifier player : List.of(ada, bob)) {
                Room room = new Room(GameFixtures.played(topic), origin, ada, bob, null, NOW);
                refused(() -> room.cancel(eve, NOW), 400, "room:playerNotInRoom");
                assertThat(room.cancel(player, NOW).getStatus()).isEqualTo(RoomStatus.CANCELLED);
            }
        }
    }

    @Test
    void theGuestOfASharedRoomCancelsOnlyOnceSeated() {
        refused(() -> shared.cancel(bob, NOW), 400, "room:playerNotInRoom");
        assertThat(shared.enter(bob).cancel(bob, NOW).getStatus()).isEqualTo(RoomStatus.CANCELLED);
    }

    @Test
    void anEndedRoomIgnoresEveryGesture() {
        named.cancel(NOW);
        named.enter(ada).enter(eve).leave(ada).remind(eve, NOW).expire(NOW.plus(Duration.ofDays(2)));
        assertThat(named.getStatus()).isEqualTo(RoomStatus.CANCELLED);
    }

    @Test
    void aRoomStaysOpenOneDay() {
        assertThat(named.expire(NOW.plus(Duration.ofDays(1)).minusMillis(1)).getStatus()).isEqualTo(RoomStatus.WAITING_PLAYERS);
        assertThat(named.expire(NOW.plus(Duration.ofDays(1))).getStatus()).isEqualTo(RoomStatus.EXPIRED);
    }

    @Test
    void theBotIsThereFromTheStartAndIsNotAPlayerOfTheRoom() {
        Room training = training();
        assertThat(training.players()).containsExactly(ada);
        assertThat(training.enter(ada).ready()).isTrue();
    }
}
