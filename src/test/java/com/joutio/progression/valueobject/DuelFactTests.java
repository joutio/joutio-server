package com.joutio.progression.valueobject;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DuelFactTests {

    static DuelFact duel(DuelOutcome outcome, int score) {
        return new DuelFact(new GameIdentifier(UUID.randomUUID()), new TopicIdentifier(UUID.randomUUID()), new PlayerIdentifier(UUID.randomUUID()), outcome,
                new DuelTally(score, 0, 0, 0), LocalDate.of(2026, 12, 1), Instant.EPOCH);
    }

    @Test
    void theXpIsTheScorePlusTheVictoryBonus() {
        assertThat(duel(DuelOutcome.WIN, 100).xp()).isEqualTo(150);
        assertThat(duel(DuelOutcome.DRAW, 100).xp()).isEqualTo(100);
        assertThat(duel(DuelOutcome.LOSS, 100).xp()).isEqualTo(100);
    }

    @Test
    void onlyTheMaximumScoreIsPerfect() {
        assertThat(duel(DuelOutcome.WIN, 160).perfect()).isTrue();
        assertThat(duel(DuelOutcome.WIN, 159).perfect()).isFalse();
    }
}
