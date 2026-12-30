package com.joutio.presence.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.entity.Connection;
import com.joutio.presence.event.VisitEvent.PlayerDisconnected;
import com.joutio.presence.event.VisitEvent.PlayerReconnected;
import com.joutio.presence.event.VisitEvent.PlayerWentOffline;
import com.joutio.presence.identifier.ConnectionIdentifier;
import com.joutio.presence.identifier.ServerIdentifier;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.modulith.test.Scenario;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = "joutio.presence.grace=0s")
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
class VisitServiceTests {

    /** Son battement achève chaque seconde les visites finies : ici, seul le test le fait. */
    @MockitoBean ConnectionService heartbeat;

    @Autowired VisitService visits;
    @Autowired AccountService accounts;

    PlayerIdentifier ada;

    @BeforeEach
    void newPlayer() {
        ada = new PlayerIdentifier(UUID.randomUUID());
        accounts.register(new AccountIdentifier(ada.id()), new Email(ada.id() + "@joutio.test"), null);
    }

    ConnectionIdentifier opened() {
        Connection connection = new Connection(new ConnectionIdentifier(UUID.randomUUID()), new ServerIdentifier(UUID.randomUUID()), null);
        visits.open(ada, connection);
        return connection.getId();
    }

    @Test
    void theLastConnectionClosedOpensTheGraceAndAReturnEndsIt(Scenario scenario) {
        ConnectionIdentifier phone = opened();
        ConnectionIdentifier laptop = opened();
        visits.close(phone);
        assertThat(visits.online(ada)).isTrue();
        assertThat(visits.leavesAt(ada)).isEmpty();
        scenario.stimulate(() -> visits.close(laptop)).andWaitForEventOfType(PlayerDisconnected.class)
                .matching(event -> event.player().equals(ada)).toArrive();
        assertThat(visits.online(ada)).isFalse();
        assertThat(visits.leavesAt(ada)).isPresent();
        scenario.stimulate(() -> opened()).andWaitForEventOfType(PlayerReconnected.class)
                .matching(event -> event.player().equals(ada)).toArrive();
        visits.end(ada);
        assertThat(visits.lastSeenAt(ada)).isEmpty();
    }

    @Test
    void endingAVisitAnnouncesIt(Scenario scenario) {
        visits.close(opened());
        scenario.stimulate(() -> visits.end(ada)).andWaitForEventOfType(PlayerWentOffline.class)
                .matching(event -> event.player().equals(ada)).toArriveAndVerify(event ->
                        assertThat(visits.lastSeenAt(ada)).contains(event.at()));
    }

    @Test
    void aDeletedAccountHasNoLastVisit(Scenario scenario) {
        visits.close(opened());
        visits.end(ada);
        scenario.publish(new AccountDeleted(new AccountIdentifier(ada.id())))
                .andWaitForStateChange(() -> visits.lastSeenAt(ada), Optional::isEmpty);
    }

    @Test
    void twoDevicesLeavingTogetherOpenTheSameGrace() {
        CompletableFuture.allOf(Stream.of(opened(), opened()).map(it -> CompletableFuture.runAsync(() -> visits.close(it)))
                .toArray(CompletableFuture[]::new)).join();
        assertThat(visits.online(ada)).isFalse();
        assertThat(visits.leavesAt(ada)).isPresent();
    }

    /** Deux instances achèvent la même visite : une seule l'annonce, car la seconde la trouve finie. */
    @Test
    void twoServersEndTheSameVisitOnce() {
        visits.close(opened());
        CompletableFuture.allOf(Stream.of(1, 2).map(it -> CompletableFuture.runAsync(() -> visits.end(ada)))
                .toArray(CompletableFuture[]::new)).join();
        assertThat(visits.lastSeenAt(ada)).isPresent();
        assertThat(visits.leavesAt(ada)).isEmpty();
    }
}
