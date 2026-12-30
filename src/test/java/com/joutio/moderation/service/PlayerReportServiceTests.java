package com.joutio.moderation.service;

import com.joutio.identity.aggregate.Account;
import static com.joutio.moderation.service.ModerationFixtures.finished;
import static com.joutio.moderation.service.ModerationFixtures.game;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameService;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.moderation.aggregate.ReportedPlayer;
import com.joutio.moderation.entity.PlayerReport;
import com.joutio.moderation.identifier.PlayerReportIdentifier;
import com.joutio.moderation.valueobject.PlayerReportReason;
import com.joutio.moderation.valueobject.ReportContext;
import com.joutio.moderation.valueobject.ReportOutcome;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.shared.exception.Problem;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.repository.Questions;
import com.joutio.topic.repository.Topics;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = BootstrapMode.ALL_DEPENDENCIES)
class PlayerReportServiceTests {

    @Autowired PlayerReportService service;
    @Autowired GameService games;
    @Autowired Topics topics;
    @Autowired Questions questions;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;

    PlayerIdentifier ada;
    PlayerIdentifier bob;

    @BeforeEach
    void twoPlayers() {
        ada = player();
        bob = player();
    }

    @Test
    void oneDoesNotReportOneself() {
        assertRefused(() -> report(ada, ada, null), 403, "urn:joutio:user:reportNotAllowed");
    }

    @Test
    void theSystemAccountIsProtected() {
        assertRefused(() -> report(ada, new PlayerIdentifier(AccountIdentifier.SYSTEM.id()), null), 403, "urn:joutio:user:protectedAccount");
    }

    @Test
    void anUnknownPlayerIsNotFound() {
        assertRefused(() -> report(ada, new PlayerIdentifier(UUID.randomUUID()), null), 404, "urn:joutio:user:notFound");
    }

    @Test
    void aDeletedPlayerIsNotReported() {
        accounts.delete(new AccountIdentifier(bob.id()));
        assertRefused(() -> report(ada, bob, null), 400, "urn:joutio:userReport:targetDeleted");
    }

    @Test
    void anUnknownGameIsNotFound() {
        assertRefused(() -> report(ada, bob, new GameIdentifier(UUID.randomUUID())), 404, "urn:joutio:game:notFound");
    }

    @Test
    void aGameInProgressOrNotBetweenThemIsRefused() {
        Topic topic = ModerationFixtures.topic(topics, ada);
        List<Question> sheets = ModerationFixtures.questions(questions, topic);
        PlayerIdentifier carol = player();

        GameIdentifier running = game(games, topic, sheets, ada, bob);
        assertRefused(() -> report(ada, bob, running), 403, "urn:joutio:user:reportNotAllowed");
        GameIdentifier withoutAda = finished(games, topic, sheets, bob, carol);
        assertRefused(() -> report(ada, bob, withoutAda), 403, "urn:joutio:user:reportNotAllowed");
        GameIdentifier withoutBob = finished(games, topic, sheets, ada, carol);
        assertRefused(() -> report(ada, bob, withoutBob), 403, "urn:joutio:user:reportNotAllowed");

        GameIdentifier theirs = finished(games, topic, sheets, ada, bob);
        report(ada, bob, theirs);

        assertThat(reported(bob).getReports()).singleElement().satisfies(report -> {
            assertThat(report.getContext()).isEqualTo(ReportContext.GAME);
            assertThat(report.getGame().getId()).isEqualTo(theirs);
        });
    }

    @Test
    void aSecondReportWhileOneIsOpenChangesNothing() {
        report(ada, bob, null);
        report(ada, bob, null);

        assertThat(reported(bob).getReports()).singleElement().satisfies(report -> {
            assertThat(report.getContext()).isEqualTo(ReportContext.PROFILE);
            assertThat(report.getReportedPseudonym()).isEqualTo(players.find(bob).orElseThrow().getPseudonym().pseudonym());
        });
    }

    @Test
    void aResolvedReportLetsTheSamePlayerReportAgain() {
        report(ada, bob, null);
        ReportedPlayer thread = reported(bob);
        PlayerReportIdentifier first = thread.getReports().getFirst().getId();

        service.resolve(thread.getId(), first, ReportOutcome.DISMISSED, "rien", ada);
        service.resolve(thread.getId(), first, ReportOutcome.RESOLVED, "sans effet", ada);
        report(ada, bob, null);

        assertThat(reported(bob).getId()).isEqualTo(thread.getId());
        assertThat(reported(bob).getReports()).extracting(PlayerReport::getStatus)
                .containsExactlyInAnyOrder(ReportStatus.DISMISSED, ReportStatus.OPEN);
        assertRefused(() -> service.resolve(thread.getId(), new PlayerReportIdentifier(UUID.randomUUID()), ReportOutcome.RESOLVED, null, ada),
                404, "urn:joutio:user:reportNotFound");
    }

    @Test
    void theAccountCountsItsReports() {
        report(ada, bob, null);
        report(player(), bob, null);
        await().untilAsserted(() -> assertThat(counts(bob)).containsExactly(2, 2));
        assertThat(account(bob).getLastReportedAt()).isNotNull();

        ReportedPlayer thread = reported(bob);
        service.resolve(thread.getId(), thread.getReports().getFirst().getId(), ReportOutcome.RESOLVED, null, ada);

        await().untilAsserted(() -> assertThat(counts(bob)).containsExactly(1, 2));
    }

    @Test
    void aDeletedAccountLeavesNoReport() {
        report(ada, bob, null);
        report(bob, ada, null);
        await().untilAsserted(() -> assertThat(counts(bob)).containsExactly(1, 1));

        accounts.delete(new AccountIdentifier(ada.id()));

        await().untilAsserted(() -> {
            assertThat(service.find(ada)).isEmpty();
            assertThat(reported(bob).getReports()).isEmpty();
            assertThat(counts(bob)).containsExactly(0, 0);
        });
    }

    private PlayerIdentifier player() {
        return ModerationFixtures.player(accounts, players);
    }

    private void report(PlayerIdentifier reporter, PlayerIdentifier target, GameIdentifier game) {
        service.report(reporter, target, Set.of(PlayerReportReason.SPAM), null, game);
    }

    private ReportedPlayer reported(PlayerIdentifier target) {
        return service.find(target).orElseThrow();
    }

    private Account account(PlayerIdentifier player) {
        return accounts.find(new AccountIdentifier(player.id())).orElseThrow();
    }

    private List<Integer> counts(PlayerIdentifier player) {
        return List.of(account(player).getOpenReports(), account(player).getTotalReports());
    }

    private static void assertRefused(Runnable action, int status, String type) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(Problem.class, problem -> {
            assertThat(problem.getStatusCode().value()).isEqualTo(status);
            assertThat(problem.getBody().getType()).hasToString(type);
        });
    }
}
