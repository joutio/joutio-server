package com.joutio.matchmaking.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.game.GameFixtures;
import com.joutio.matchmaking.identifier.RoomIdentifier;
import com.joutio.matchmaking.valueobject.MatchmakingStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MatchmakingTests {

    static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

    final Matchmaking search = new Matchmaking(new PlayerIdentifier(UUID.randomUUID()), GameFixtures.played(new TopicIdentifier(UUID.randomUUID())), 200, NOW);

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
        search.match(new PlayerIdentifier(UUID.randomUUID()), new RoomIdentifier(UUID.randomUUID()), NOW);
        search.cancel(NOW).expire(NOW.plusSeconds(70));
        assertThat(search.getStatus()).isEqualTo(MatchmakingStatus.COMPLETED);
    }
}
