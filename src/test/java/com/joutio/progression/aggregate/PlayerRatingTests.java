package com.joutio.progression.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.valueobject.DuelOutcome;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlayerRatingTests {

    static int after(int opponentRating, DuelOutcome outcome) {
        return rating().played(opponentRating, outcome).getRating();
    }

    static PlayerRating rating() {
        return new PlayerRating(new PlayerIdentifier(UUID.randomUUID()));
    }

    @Test
    void equalRatingsMoveByHalfOfK() {
        assertThat(rating().getRating()).isEqualTo(200);
        assertThat(after(200, DuelOutcome.WIN)).isEqualTo(210);
        assertThat(after(200, DuelOutcome.DRAW)).isEqualTo(200);
        assertThat(after(200, DuelOutcome.LOSS)).isEqualTo(190);
    }

    @Test
    void beatingAStrongerPlayerPaysMore() {
        assertThat(after(600, DuelOutcome.WIN)).isGreaterThan(after(200, DuelOutcome.WIN));
    }

    @Test
    void theRatingNeverGoesBelowZeroAndThePeakStays() {
        PlayerRating rating = rating();
        for (int i = 0; i < 40; i++) {
            assertThat(rating.played(0, DuelOutcome.LOSS).getRating()).isNotNegative();
        }
        assertThat(rating.getRating()).isZero();
        assertThat(rating.getPeakRating()).isEqualTo(200);
        assertThat(rating.getRatedGames()).isEqualTo(40);
    }
}
