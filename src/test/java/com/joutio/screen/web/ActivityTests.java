package com.joutio.screen.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.game.GameFixtures;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.modulith.moments.MinuteHasPassed;

/** Ce que la supervision sait du jeu. */
class ActivityTests extends PlayersScreenTestSupport {

    @Autowired MeterRegistry meters;
    @Autowired ApplicationEventPublisher events;

    double counted(String name, String... tags) {
        return meters.get(name).tags(tags).counter().count();
    }

    @Test
    void aRegistrationAndAGameAreCountedOnce() {
        double registered = counted("joutio.accounts.registered");
        double duels = counted("joutio.games", "outcome", "ended", "opponent", "player");
        double trainings = counted("joutio.games", "outcome", "ended", "opponent", "bot");
        PlayerIdentifier ada = player();
        PlayerIdentifier bob = player();
        TopicIdentifier topic = topic("Rome");

        wonBy(ada, bob, topic);
        trained(ada, topic);

        await().untilAsserted(() -> {
            assertThat(counted("joutio.accounts.registered")).isEqualTo(registered + 2);
            assertThat(counted("joutio.games", "outcome", "ended", "opponent", "player")).isEqualTo(duels + 1);
            assertThat(counted("joutio.games", "outcome", "ended", "opponent", "bot")).isEqualTo(trainings + 1);
        });
    }

    @Test
    void theGamesBeingPlayedAreReadEachMinute() {
        jdbc.sql("update game set status = 'CANCELED' where status = 'IN_PROGRESS'").update();
        games.create(played(topic("Rome")), GameFixtures.opponents(player(), player()), GameFixtures.questions());

        events.publishEvent(MinuteHasPassed.of(LocalDateTime.now()));

        assertThat(meters.get("joutio.games.running").gauge().value()).isEqualTo(1);
    }
}
