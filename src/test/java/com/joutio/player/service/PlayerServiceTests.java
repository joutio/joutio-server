package com.joutio.player.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.identity.event.AccountEvent.AccountRegistered;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.valueobject.Bio;
import com.joutio.player.valueobject.Pseudonym;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.Scenario;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = ApplicationModuleTest.BootstrapMode.DIRECT_DEPENDENCIES)
class PlayerServiceTests {

    @Autowired PlayerService players;
    @Autowired FollowService follows;
    @Autowired BlockService blocks;
    @Autowired JdbcClient jdbc;

    PlayerIdentifier register(Scenario scenario) {
        PlayerIdentifier player = new PlayerIdentifier(UUID.randomUUID());
        scenario.publish(new AccountRegistered(new AccountIdentifier(player.id()))).andWaitForStateChange(() -> players.find(player).isPresent(), it -> it).andVerify(it -> {});
        return player;
    }

    /** Une réaction est finie quand sa ligne a quitté le registre. */
    void reactTo(AccountRegistered event, Scenario scenario) {
        scenario.publish(event).andWaitForStateChange(() -> jdbc.sql("select count(*) from event_publication where completion_date is null and serialized_event like ?")
                .param("%" + event.account().id() + "%").query(Integer.class).single() == 0, it -> it).andVerify(it -> {});
    }

    Pseudonym pseudonymOf(PlayerIdentifier player) {
        return players.find(player).orElseThrow().getPseudonym();
    }

    @Test
    void aPlayerIsBornWithItsAccountAndItsDefaults(Scenario scenario) {
        Player player = players.find(register(scenario)).orElseThrow();
        assertThat(player.getPseudonym()).isEqualTo(Pseudonym.proposedFor(player.getId(), 0));
        assertThat(player.getLanguage()).isEqualTo(Language.FR);
        assertThat(player.isAutoTrainOnTimeout()).isTrue();
        assertThat(player.getBio()).isNull();
    }

    @Test
    void aRepeatedRegistrationKeepsThePlayer(Scenario scenario) {
        PlayerIdentifier ada = register(scenario);
        players.updatePseudonym(ada, new Pseudonym("Ada_" + ada.id().toString().substring(0, 8)));
        reactTo(new AccountRegistered(new AccountIdentifier(ada.id())), scenario);
        assertThat(pseudonymOf(ada).pseudonym()).startsWith("Ada_");
    }

    @Test
    void aTakenProposalIsReplacedByTheNextOne(Scenario scenario) {
        PlayerIdentifier ada = register(scenario);
        PlayerIdentifier bob = new PlayerIdentifier(UUID.randomUUID());
        players.updatePseudonym(ada, Pseudonym.proposedFor(bob, 0));
        reactTo(new AccountRegistered(new AccountIdentifier(bob.id())), scenario);
        assertThat(pseudonymOf(bob)).isEqualTo(Pseudonym.proposedFor(bob, 1));
    }

    @Test
    void aPseudonymIsUniqueWhateverItsCase(Scenario scenario) {
        PlayerIdentifier ada = register(scenario);
        PlayerIdentifier bob = register(scenario);
        String taken = pseudonymOf(ada).pseudonym();
        assertThatThrownBy(() -> players.updatePseudonym(bob, new Pseudonym(taken.toUpperCase()))).isInstanceOfSatisfying(Problem.class,
                it -> assertThat(it.getBody().getType()).hasToString("urn:joutio:profile:pseudonymTaken"));
        players.updatePseudonym(ada, new Pseudonym(taken.toUpperCase()));
        assertThat(pseudonymOf(ada).pseudonym()).isEqualTo(taken.toUpperCase());
    }

    @Test
    void twoPlayersTakingTheSamePseudonymTogetherOnlyOneGetsIt(Scenario scenario) {
        PlayerIdentifier ada = register(scenario);
        PlayerIdentifier bob = register(scenario);
        Pseudonym wanted = new Pseudonym("Neo" + ada.id().toString().substring(0, 8));
        long refused = Stream.of(ada, bob).map(player -> CompletableFuture.supplyAsync(() -> {
            try {
                players.updatePseudonym(player, wanted);
                return 0;
            } catch (Problem taken) {
                return 1;
            }
        })).toList().stream().mapToInt(CompletableFuture::join).sum();
        assertThat(refused).isEqualTo(1);
    }

    @Test
    void anErasedBioIsGone(Scenario scenario) {
        PlayerIdentifier ada = register(scenario);
        players.updateBio(ada, new Bio("  Bonjour  "));
        assertThat(players.find(ada).orElseThrow().getBio()).isEqualTo(new Bio("Bonjour"));
        players.updateBio(ada, null);
        assertThat(players.find(ada).orElseThrow().getBio()).isNull();
    }

    @Test
    void theSystemPlaysUnderItsOwnName(Scenario scenario) {
        PlayerIdentifier system = new PlayerIdentifier(AccountIdentifier.SYSTEM.id());
        scenario.publish(new AccountRegistered(AccountIdentifier.SYSTEM)).andWaitForStateChange(() -> players.find(system).isPresent(), it -> it).andVerify(it -> {});
        assertThat(pseudonymOf(system)).isEqualTo(new Pseudonym("JoutioBot"));
    }

    @Test
    void blockingEndsTheFollowsBothWaysAndForbidsNewOnes(Scenario scenario) {
        PlayerIdentifier ada = register(scenario);
        PlayerIdentifier bob = register(scenario);
        follows.follow(ada, bob);
        follows.follow(bob, ada);
        blocks.block(ada, bob);
        assertThat(follows.follows(ada, bob) || follows.follows(bob, ada)).isFalse();
        assertThatThrownBy(() -> follows.follow(bob, ada)).isInstanceOfSatisfying(Problem.class,
                it -> assertThat(it.getBody().getType()).hasToString("urn:joutio:player:unavailable"));
    }

    @Test
    void aDeletedAccountLeavesNoTrace(Scenario scenario) {
        PlayerIdentifier ada = register(scenario);
        PlayerIdentifier bob = register(scenario);
        PlayerIdentifier eve = register(scenario);
        follows.follow(ada, bob);
        follows.follow(bob, ada);
        blocks.block(eve, ada);
        scenario.publish(new AccountDeleted(new AccountIdentifier(ada.id())))
                .andWaitForStateChange(() -> players.find(ada).isEmpty() && follows.followers(bob) == 0 && follows.following(bob) == 0 && blocks.blockedBy(eve).isEmpty(), it -> it)
                .andVerify(it -> {});
    }
}
