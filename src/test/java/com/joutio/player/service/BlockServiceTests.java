package com.joutio.player.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.TestcontainersConfiguration;
import com.joutio.player.event.BlockEvent.PlayerBlocked;
import com.joutio.player.event.BlockEvent.PlayerUnblocked;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.PublishedEvents;
import org.springframework.modulith.test.Scenario;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = ApplicationModuleTest.BootstrapMode.DIRECT_DEPENDENCIES)
class BlockServiceTests {

    @Autowired BlockService blocks;

    PlayerIdentifier ada;
    PlayerIdentifier bob;

    @BeforeEach
    void newPlayers() {
        ada = new PlayerIdentifier(UUID.randomUUID());
        bob = new PlayerIdentifier(UUID.randomUUID());
    }

    @Test
    void blockingAnnouncesIt(Scenario scenario) {
        scenario.stimulate(() -> blocks.block(ada, bob)).andWaitForEventOfType(PlayerBlocked.class)
                .matching(event -> event.blocked().equals(bob)).toArrive();
    }

    @Test
    void blockingTwiceAnnouncesItOnce(PublishedEvents events) {
        blocks.block(ada, bob);
        blocks.block(ada, bob);
        assertThat(events.ofType(PlayerBlocked.class).matching(event -> event.blocked().equals(bob))).hasSize(1);
    }

    @Test
    void unblockingAnnouncesItOnce(PublishedEvents events) {
        blocks.block(ada, bob);
        blocks.unblock(ada, bob);
        blocks.unblock(ada, bob);
        assertThat(blocks.blockedBy(ada)).isEmpty();
        assertThat(events.ofType(PlayerUnblocked.class).matching(event -> event.blocked().equals(bob))).hasSize(1);
    }

    @Test
    void simultaneousUnblocksBothSucceed() {
        blocks.block(ada, bob);
        CompletableFuture.allOf(IntStream.range(0, 8).mapToObj(it -> CompletableFuture.runAsync(() -> blocks.unblock(ada, bob)))
                .toArray(CompletableFuture[]::new)).join();
        assertThat(blocks.blockedBy(ada)).isEmpty();
    }

    @Test
    void simultaneousBlocksCreateOnlyOne() {
        CompletableFuture.allOf(IntStream.range(0, 8).mapToObj(it -> CompletableFuture.runAsync(() -> blocks.block(ada, bob)))
                .toArray(CompletableFuture[]::new)).join();
        assertThat(blocks.blockedBy(ada)).hasSize(1);
    }
}
