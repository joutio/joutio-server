package com.joutio.matchmaking.aggregate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.ChallengeStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class ChallengeTests {

    static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    final PlayerIdentifier ada = new PlayerIdentifier(UUID.randomUUID());
    final PlayerIdentifier bob = new PlayerIdentifier(UUID.randomUUID());
    final TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());
    final RoomIdentifier room = new RoomIdentifier(UUID.randomUUID());
    final Challenge challenge = new Challenge(ada, bob, topic, null, NOW);

    static void refused(ThrowingCallable action, int status, String code) {
        assertThatThrownBy(action).isInstanceOfSatisfying(Problem.class, it -> {
            assertThat(it.getStatusCode().value()).isEqualTo(status);
            assertThat(it.getBody().getType()).hasToString("urn:joutio:" + code);
        });
    }

    @Test
    void nobodyChallengesThemselves() {
        refused(() -> new Challenge(ada, ada, topic, null, NOW), 400, "challenge:self");
    }

    @Test
    void onlyTheOpponentAnswersAndOnlyTheIssuerRemindsOrCancels() {
        refused(() -> challenge.requireOpponent(ada), 403, "challenge:notAllowed");
        refused(() -> challenge.decline(ada, NOW), 403, "challenge:notAllowed");
        refused(() -> challenge.remind(bob, NOW), 403, "challenge:notAllowed");
        refused(() -> challenge.cancel(bob, NOW), 403, "challenge:notAllowed");
    }

    @Test
    void anExpiredChallengeCannotBeAccepted() {
        Instant deadline = NOW.plus(Duration.ofDays(1));
        challenge.requirePending(deadline.minusMillis(1));
        assertThat(challenge.expire(deadline.minusMillis(1)).getStatus()).isEqualTo(ChallengeStatus.PENDING);
        refused(() -> challenge.requirePending(deadline), 409, "challenge:notPending");
        assertThat(challenge.expire(deadline).getStatus()).isEqualTo(ChallengeStatus.EXPIRED);
        refused(() -> challenge.decline(bob, deadline), 409, "challenge:notPending");
    }

    @Test
    void aRematchWaitsTenSeconds() {
        assertThat(new Challenge(ada, bob, topic, new GameIdentifier(UUID.randomUUID()), NOW).getExpiresAt()).isEqualTo(NOW.plusSeconds(10));
        assertThat(challenge.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(1)));
    }

    @Test
    void theIssuerRemindsEveryTenMinutes() {
        refused(() -> challenge.remind(ada, NOW.plus(Duration.ofMinutes(9))), 400, "challenge:reminderCooldown");
        Instant first = NOW.plus(Duration.ofMinutes(10));
        challenge.remind(ada, first);
        assertThat(challenge.getRemindableAt()).isEqualTo(first.plus(Duration.ofMinutes(10)));
        assertThatThrownBy(() -> challenge.remind(ada, first)).isInstanceOfSatisfying(Problem.class,
                it -> assertThat(it.getBody().getProperties()).containsValue(java.util.Map.of("remindableAt", first.plus(Duration.ofMinutes(10)))));
    }

    @Test
    void decliningTwiceChangesNothing() {
        challenge.decline(bob, NOW).decline(bob, NOW.plusSeconds(1));
        assertThat(challenge.getStatus()).isEqualTo(ChallengeStatus.DECLINED);
        assertThat(challenge.getEndedAt()).isEqualTo(NOW);
    }

    @Test
    void aSettledChallengeIsNeitherRemindedNorCancelledNorDeclined() {
        challenge.accept(room, NOW);
        challenge.remind(ada, NOW.plus(Duration.ofHours(2))).cancel(ada, NOW).expire(NOW.plus(Duration.ofHours(2)));
        assertThat(challenge.getStatus()).isEqualTo(ChallengeStatus.ROOM_OPENED);
        refused(() -> challenge.decline(bob, NOW), 409, "challenge:notPending");
    }
}
