package com.joutio.game.aggregate;

import static com.joutio.game.GameFixtures.ADA;
import static com.joutio.game.GameFixtures.BOB;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GameResultTests {

    GameResult result = new GameResult(new GameIdentifier(UUID.randomUUID()), ADA, BOB);

    @Test
    void aPlayerEntersThenLeaves() {
        result.enter(BOB);
        assertThat(result.present(BOB)).isTrue();
        assertThat(result.present(ADA)).isFalse();
        result.leave(BOB);
        assertThat(result.present(BOB)).isFalse();
    }

    @Test
    void aStrangerIsRefused() {
        var stranger = new PlayerIdentifier(UUID.randomUUID());
        assertThatThrownBy(() -> result.enter(stranger)).isInstanceOf(Problem.class);
        assertThatThrownBy(() -> result.leave(stranger)).isInstanceOf(Problem.class);
        assertThat(result.present(stranger)).isFalse();
    }
}
