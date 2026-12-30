package com.joutio.topic.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.modulith.test.Scenario;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
class TopicFollowServiceTests {

    @Autowired TopicFollowService follows;
    @Autowired JdbcClient jdbc;

    PlayerIdentifier ada;
    TopicIdentifier topic;

    @BeforeEach
    void newFollower() {
        ada = new PlayerIdentifier(UUID.randomUUID());
        topic = new TopicIdentifier(UUID.randomUUID());
    }

    long followed() {
        return jdbc.sql("select count(*) from topic_follow where player = ?").param(ada.id()).query(Long.class).single();
    }

    @Test
    void followingTwiceKeepsOneFollow() {
        follows.follow(ada, topic);
        follows.follow(ada, topic);
        assertThat(followed()).isEqualTo(1);
        assertThat(follows.follows(ada, topic)).isTrue();
        follows.unfollow(ada, topic);
        follows.unfollow(ada, topic);
        assertThat(follows.follows(ada, topic)).isFalse();
    }

    @Test
    void twoSimultaneousFollowsCreateOnlyOne() throws Exception {
        try (var devices = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<Void> device : devices.invokeAll(IntStream.range(0, 2).<Callable<Void>>mapToObj(i -> () -> {
                follows.follow(ada, topic);
                return null;
            }).toList())) {
                device.get();
            }
        }
        assertThat(followed()).isEqualTo(1);
    }

    @Test
    void aDeletedAccountFollowsNothing(Scenario scenario) {
        follows.follow(ada, topic);
        follows.follow(ada, new TopicIdentifier(UUID.randomUUID()));
        scenario.publish(new AccountDeleted(new AccountIdentifier(ada.id())))
                .andWaitAtMost(Duration.ofSeconds(5))
                .andWaitForStateChange(this::followed, it -> it == 0)
                .andVerify(it -> {});
    }
}
