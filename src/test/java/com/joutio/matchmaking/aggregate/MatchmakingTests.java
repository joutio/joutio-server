package com.joutio.matchmaking.aggregate;

import com.joutio.game.GameFixtures;
import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.problem.MatchmakingProblem.MatchmakingEnded;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.matchmaking.problem.MatchmakingProblem.OpponentAlreadyFound;
import com.joutio.matchmaking.problem.MatchmakingProblem.OwnMatchmaking;
import com.joutio.matchmaking.valueobject.MatchmakingStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MatchmakingTests {

    static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    static final PlayedTopic ROME = GameFixtures.played(new TopicIdentifier(UUID.randomUUID()));

    final Matchmaking search = new Matchmaking(new PlayerIdentifier(UUID.randomUUID()), GameFixtures.played(new TopicIdentifier(UUID.randomUUID())), 200, NOW);
    final PlayerIdentifier other = new PlayerIdentifier(UUID.randomUUID());
    final RoomIdentifier room = new RoomIdentifier(UUID.randomUUID());

    @Test
    void aSearchStartsWhenItsScreenAsksAndOnlyOnce() {
        assertThat(search.getStatus()).isEqualTo(MatchmakingStatus.PREPARING);
        assertThat(search.searching(NOW)).isFalse();
        assertThat(search.expire(NOW.plusSeconds(120)).getStatus()).isEqualTo(MatchmakingStatus.PREPARING);
        search.start(NOW.plusSeconds(3)).start(NOW.plusSeconds(8));
        assertThat(search.getDeadlineAt()).isEqualTo(NOW.plusSeconds(63));
    }

    @Test
    void aSearchLastsOneMinute() {
        search.start(NOW);
        assertThat(search.searching(NOW.plusMillis(59_999))).isTrue();
        assertThat(search.expire(NOW.plusMillis(59_999)).getStatus()).isEqualTo(MatchmakingStatus.SEARCHING);
        assertThat(search.searching(NOW.plusSeconds(60))).isFalse();
        assertThat(search.expire(NOW.plusSeconds(60)).getStatus()).isEqualTo(MatchmakingStatus.EXPIRED);
    }

    @Test
    void anEndedSearchIgnoresCancelAndExpiry() {
        search.start(NOW);
        search.match(other, ROME, room, NOW);
        search.cancel(NOW).expire(NOW.plusSeconds(70));
        assertThat(search.getStatus()).isEqualTo(MatchmakingStatus.COMPLETED);
    }

    @Test
    void aRandomSearchLearnsItsTopicWithItsOpponent() {
        Matchmaking random = new Matchmaking(new PlayerIdentifier(UUID.randomUUID()), null, 200, NOW).start(NOW);
        assertThat(random.playedTopic()).isNull();
        assertThat(random.match(other, ROME, room, NOW).playedTopic()).isEqualTo(ROME);
    }

    @Test
    void aSearchKeepsTheTopicItStartedWith() {
        PlayedTopic started = search.playedTopic();
        assertThat(search.start(NOW).match(other, ROME, room, NOW).playedTopic()).isEqualTo(started);
    }

    @Test
    void onlyAnOpenSearchOfSomeoneElseCanBeChosen() {
        assertThatThrownBy(() -> search.requireOpenTo(other, NOW)).isInstanceOf(MatchmakingEnded.class);
        search.start(NOW);
        assertThat(search.requireOpenTo(other, NOW)).isSameAs(search);
        assertThatThrownBy(() -> search.requireOpenTo(search.getPlayer().getId(), NOW)).isInstanceOf(OwnMatchmaking.class);
        assertThatThrownBy(() -> search.requireOpenTo(other, NOW.plusSeconds(60))).isInstanceOf(MatchmakingEnded.class);
        search.match(new PlayerIdentifier(UUID.randomUUID()), ROME, room, NOW);
        assertThatThrownBy(() -> search.requireOpenTo(other, NOW)).isInstanceOf(OpponentAlreadyFound.class);
    }
}
