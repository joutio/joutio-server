package com.joutio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.awaitility.Awaitility.await;

import com.joutio.game.GameFixtures;
import com.joutio.game.service.GameService;
import com.joutio.player.event.BlockEvent.PlayerBlocked;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.modulith.moments.support.TimeMachine;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "spring.modulith.moments.enable-time-machine=true")
class ReactionTests {

    static class Fragile {
        static final AtomicInteger CALLS = new AtomicInteger();
        static volatile boolean broken;

        @ApplicationModuleListener
        void on(PlayerBlocked event) {
            if (CALLS.incrementAndGet() == 1 || broken) {
                throw new IllegalStateException("première fois en échec");
            }
        }
    }

    @TestConfiguration
    static class Reactions {
        @Bean
        Fragile fragile() {
            return new Fragile();
        }
    }

    @Autowired BlockService blocks;
    @Autowired GameService games;
    @Autowired TimeMachine time;
    @Autowired JdbcClient jdbc;
    @Autowired MeterRegistry meters;

    @BeforeEach
    void theReactionFailsOnce() {
        Fragile.CALLS.set(0);
        Fragile.broken = false;
    }

    @Test
    void aFailedReactionIsRetriedOnlyOnce() {
        blocks.block(new PlayerIdentifier(UUID.randomUUID()), new PlayerIdentifier(UUID.randomUUID()));
        await().atMost(Duration.ofSeconds(3)).until(() -> statuses().equals("FAILED"));
        time.shiftBy(Duration.ofMinutes(1));
        await().atMost(Duration.ofSeconds(3)).until(() -> statuses().isEmpty());
        time.shiftBy(Duration.ofMinutes(5));
        assertThat(Fragile.CALLS).hasValue(2);
    }

    /** Vingt échecs, donc vingt minutes : la réaction est mise de côté, comptée, et repart à la main une fois le code corrigé. */
    @Test
    void anAbandonedReactionIsCountedAndCanBeRunAgain() {
        Fragile.broken = true;
        blocks.block(new PlayerIdentifier(UUID.randomUUID()), new PlayerIdentifier(UUID.randomUUID()));
        for (int calls = 1; calls <= 20; calls++) {
            await().atMost(Duration.ofSeconds(3)).untilAtomic(Fragile.CALLS, equalTo(calls));
            await().atMost(Duration.ofSeconds(3)).until(() -> statuses().equals("FAILED"));
            time.shiftBy(Duration.ofMinutes(1));
        }
        await().atMost(Duration.ofSeconds(3)).until(() -> statuses().equals("ABANDONED"));
        time.shiftBy(Duration.ofHours(2));
        assertThat(statuses()).isEqualTo("ABANDONED");
        assertThat(meters.get("joutio.reactions.abandoned").gauge().value()).isEqualTo(1);

        Fragile.broken = false;
        jdbc.sql("update event_publication set status = 'FAILED', completion_date = null, completion_attempts = 0 where status = 'ABANDONED'").update();
        time.shiftBy(Duration.ofMinutes(1));
        await().atMost(Duration.ofSeconds(3)).until(() -> statuses().isEmpty());
    }

    @Test
    void aFinishedGameCountsForItsTopic() {
        UUID topic = UUID.randomUUID();
        jdbc.sql("insert into topic (id, creator, category, search_text, official, closed, updated_by, status, plays, created_at, updated_at, version) values (?, ?, 'HISTORY', '', false, false, gen_random_uuid(), 'PUBLISHED', 0, now(), now(), 0)")
                .params(topic, UUID.randomUUID()).update();
        PlayerIdentifier ada = new PlayerIdentifier(UUID.randomUUID());
        PlayerIdentifier bob = new PlayerIdentifier(UUID.randomUUID());
        games.forfeit(games.create(GameFixtures.played(new TopicIdentifier(topic)), GameFixtures.opponents(ada, bob), GameFixtures.questions()), bob);
        await().atMost(Duration.ofSeconds(3)).until(() -> jdbc.sql("select plays from topic where id = ?").param(topic).query(Integer.class).single() == 1);
        await().atMost(Duration.ofSeconds(3)).until(() -> statuses().isEmpty());
    }

    private String statuses() {
        return jdbc.sql("select coalesce(string_agg(status, ','), '') from event_publication where status <> 'COMPLETED'").query(String.class).single();
    }
}
