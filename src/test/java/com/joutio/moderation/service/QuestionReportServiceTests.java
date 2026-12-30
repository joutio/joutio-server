package com.joutio.moderation.service;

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
import com.joutio.moderation.aggregate.ReportedQuestion;
import com.joutio.moderation.entity.QuestionReport;
import com.joutio.moderation.event.QuestionReportEvent.QuestionReportThresholdReached;
import com.joutio.moderation.valueobject.QuestionReportReason;
import com.joutio.moderation.valueobject.QuestionReportReasons;
import com.joutio.moderation.valueobject.ReportComment;
import com.joutio.moderation.valueobject.ReportOutcome;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.repository.Questions;
import com.joutio.topic.repository.Topics;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.SuspensionReason;
import com.joutio.topic.valueobject.Wording;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.transaction.support.TransactionTemplate;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = BootstrapMode.ALL_DEPENDENCIES)
class QuestionReportServiceTests {

    @Autowired QuestionReportService service;
    @Autowired QuestionReportImageTraceService trace;
    @Autowired QuestionService workshop;
    @Autowired GameService games;
    @Autowired Topics topics;
    @Autowired Questions questions;
    @Autowired AccountService accounts;
    @Autowired PlayerService players;
    @Autowired ApplicationEventPublisher events;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient jdbc;

    PlayerIdentifier creator;
    PlayerIdentifier ada;
    Topic topic;
    List<Question> sheets;
    QuestionIdentifier question;

    @BeforeEach
    void publishedQuestions() {
        creator = player();
        ada = player();
        topic = ModerationFixtures.topic(topics, creator);
        sheets = ModerationFixtures.questions(questions, topic);
        question = sheets.getFirst().getId();
    }

    @Test
    void onlyAPlayedQuestionIsReported() {
        PlayerIdentifier bob = player();
        GameIdentifier running = game(games, topic, sheets, ada, bob);
        assertRefused(() -> report(ada, question, running), "urn:joutio:question:reportNotAllowed");

        GameIdentifier ofOthers = finished(games, topic, sheets, bob, creator);
        assertRefused(() -> report(ada, question, ofOthers), "urn:joutio:question:reportNotAllowed");

        List<Question> others = ModerationFixtures.questions(questions, topic);
        GameIdentifier without = finished(games, topic, others, ada, bob);
        assertRefused(() -> report(ada, question, without), "urn:joutio:question:reportNotAllowed");
        assertRefused(() -> report(ada, question, new GameIdentifier(UUID.randomUUID())), "urn:joutio:question:reportNotAllowed");
        assertRefused(() -> report(ada, new QuestionIdentifier(UUID.randomUUID()), without), "urn:joutio:question:notFound");
        assertThat(service.find(question)).isEmpty();
    }

    @Test
    void aReportNeedsAReasonAndABoundedComment() {
        assertRefused(() -> new QuestionReportReasons(Set.of()), "urn:joutio:question:reportInvalid");
        assertRefused(() -> ReportComment.of("x".repeat(501)), "urn:joutio:question:reportInvalid");
        assertThat(ReportComment.of("  ")).isNull();
        assertThat(ReportComment.of("x".repeat(500))).isNotNull();
    }

    @Test
    void aPlayerHasOneOpenReport() throws Exception {
        GameIdentifier game = finished(games, topic, sheets, ada, player());
        var together = new CyclicBarrier(2);
        try (var threads = Executors.newFixedThreadPool(2)) {
            var both = IntStream.range(0, 2).mapToObj(it -> threads.submit(() -> {
                together.await();
                report(ada, question, game);
                return null;
            })).toList();
            for (var one : both) {
                one.get();
            }
        }
        report(ada, question, game);
        assertThat(reported().getReports()).hasSize(1);
    }

    @Test
    void threeReportersSuspendTheQuestion() throws Exception {
        List<PlayerIdentifier> reporters = List.of(player(), player(), player());
        List<GameIdentifier> played = reporters.stream().map(it -> finished(games, topic, sheets, it, ada)).toList();
        var together = new CyclicBarrier(3);
        try (var threads = Executors.newFixedThreadPool(3)) {
            var all = IntStream.range(0, 3).mapToObj(it -> threads.submit(() -> {
                together.await();
                report(reporters.get(it), question, played.get(it));
                return null;
            })).toList();
            for (var one : all) {
                one.get();
            }
        }
        await().untilAsserted(() -> {
            Question sheet = sheet();
            assertThat(sheet.getStatus()).isEqualTo(QuestionStatus.SUSPENDED);
            assertThat(sheet.getSuspensionReason()).isEqualTo(SuspensionReason.AUTO_REPORT_THRESHOLD);
            assertThat(sheet.getSuspensionNote()).isEqualTo("3 signalements distincts en 7 jour(s)");
            assertThat(sheet.getOpenReports()).isEqualTo(3);
        });
    }

    @Test
    void aDismissedReportStillCounts() {
        reportBy(player());
        reportBy(player());
        service.close(question, creator, ReportOutcome.DISMISSED, "rien");
        await().untilAsserted(() -> assertThat(sheet().getOpenReports()).isZero());

        reportBy(player());

        await().untilAsserted(() -> assertThat(sheet().getStatus()).isEqualTo(QuestionStatus.SUSPENDED));
    }

    @Test
    void theSameReporterTwiceCountsOnce() {
        reportBy(ada);
        service.close(question, creator, ReportOutcome.DISMISSED, null);
        reportBy(ada);
        reportBy(player());

        await().untilAsserted(() -> assertThat(sheet().getOpenReports()).isEqualTo(2));
        settled();
        assertThat(sheet().getStatus()).isEqualTo(QuestionStatus.APPROVED);
    }

    @Test
    void aReportOlderThanSevenDaysNoLongerCounts() {
        reportBy(player());
        reportBy(player());
        jdbc.sql("update question_report set reported_at = now() - interval '8 days' where reported_question = ?")
                .param(reported().getId().id()).update();

        reportBy(player());

        await().untilAsserted(() -> assertThat(sheet().getOpenReports()).isEqualTo(3));
        settled();
        assertThat(sheet().getStatus()).isEqualTo(QuestionStatus.APPROVED);
    }

    @Test
    void aResolvedReportNoLongerCounts() {
        reportBy(player());
        reportBy(player());
        service.close(question, creator, ReportOutcome.RESOLVED, null);

        reportBy(player());

        await().untilAsserted(() -> assertThat(sheet().getOpenReports()).isEqualTo(1));
        settled();
        assertThat(sheet().getStatus()).isEqualTo(QuestionStatus.APPROVED);
    }

    @Test
    void aReinstatedQuestionStartsFromZero() {
        reportBy(player());
        reportBy(player());
        reportBy(player());
        await().untilAsserted(() -> assertThat(sheet().getStatus()).isEqualTo(QuestionStatus.SUSPENDED));
        workshop.reinstate(question, creator);

        reportBy(player());

        await().untilAsserted(() -> assertThat(sheet().getOpenReports()).isEqualTo(4));
        settled();
        assertThat(sheet().getStatus()).isEqualTo(QuestionStatus.APPROVED);
    }

    @Test
    void anOldThresholdDoesNotSuspendAgain() {
        reportBy(player());
        reportBy(player());
        reportBy(player());
        await().untilAsserted(() -> assertThat(sheet().getStatus()).isEqualTo(QuestionStatus.SUSPENDED));
        Instant last = reported().lastReportedAt().orElseThrow();
        workshop.reinstate(question, creator);

        ReportedQuestion reported = reported();
        transactions.executeWithoutResult(it -> events.publishEvent(new QuestionReportThresholdReached(reported.getId(), question,
                topic.getId(), "rejoué", last)));

        settled();
        assertThat(sheet().getStatus()).isEqualTo(QuestionStatus.APPROVED);
    }

    @Test
    void theReportKeepsTheQuestionAsPlayed() {
        GameIdentifier game = finished(games, topic, sheets, ada, player());
        workshop.reword(question, creator, Language.FR, new Wording("Corrigée ?", "Rome", "Lyon", "Lille", "Nice", null));
        workshop.correct(question, creator, Choice.B);

        report(ada, question, game);

        QuestionReport report = reported().getReports().getFirst();
        assertThat(report.getPlayedText()).isEqualTo("Capitale ?");
        assertThat(report.getPlayedAnswers()).containsEntry(Choice.A, "Paris");
        assertThat(report.getPlayedCorrectAnswer()).isEqualTo(Choice.A);
        assertThat(report.getLanguage()).isEqualTo(Language.FR);
        Question now = sheet();
        assertThat(report.played().differsFrom(now.getWordings(), now.getCorrect(), now.getImageUrl())).isTrue();
        assertThat(report.played().differsFrom(sheets.getFirst().getWordings(), Choice.A, null)).isFalse();
        assertThat(report.played().differsFrom(sheets.getFirst().getWordings(), Choice.A, "image.webp")).isTrue();
    }

    @Test
    void closingDismissesEachOpenReportAndLeavesTheClosedOnes() {
        reportBy(ada);
        service.close(question, creator, ReportOutcome.RESOLVED, "corrigée");
        reportBy(player());
        reportBy(ada);

        service.close(question, creator, ReportOutcome.DISMISSED, null);
        service.close(question, creator, ReportOutcome.RESOLVED, "sans effet");

        assertThat(reported().getReports()).extracting(QuestionReport::getStatus)
                .containsExactlyInAnyOrder(ReportStatus.RESOLVED, ReportStatus.DISMISSED, ReportStatus.DISMISSED);
        await().untilAsserted(() -> assertThat(sheet().getOpenReports()).isZero());
    }

    @Test
    void onlyAManagerClosesTheReports() {
        reportBy(ada);
        assertRefused(() -> service.close(question, ada, ReportOutcome.DISMISSED, null), "urn:joutio:topic:notOwner");
        assertThat(reported().open()).isEqualTo(1);
    }

    @Test
    void aDeletedAccountLeavesNoReport() {
        PlayerIdentifier leaving = player();
        reportBy(leaving);
        reportBy(ada);
        await().untilAsserted(() -> assertThat(sheet().getOpenReports()).isEqualTo(2));

        accounts.delete(new AccountIdentifier(leaving.id()));

        await().untilAsserted(() -> {
            assertThat(reported().getReports()).extracting(it -> it.getReporter().getId()).containsExactly(ada);
            assertThat(sheet().getOpenReports()).isEqualTo(1);
        });

        accounts.delete(new AccountIdentifier(creator.id()));

        await().untilAsserted(() -> assertThat(service.find(question)).isEmpty());
    }

    @Test
    void aDeletedQuestionClosesItsReports() {
        reportBy(ada);

        workshop.delete(question, creator);

        await().untilAsserted(() -> assertThat(reported().getReports()).singleElement().satisfies(report -> {
            assertThat(report.getStatus()).isEqualTo(ReportStatus.RESOLVED);
            assertThat(report.getNote()).isEqualTo("QUESTION_DELETED");
        }));
    }

    /** La question a changé d'image et son signalement est clos : la preuve reste. */
    @Test
    void aReportKeepsThePlayedImageOnceClosed() {
        String image = "http://media/played-" + UUID.randomUUID();
        Question illustrated = questions.save(new Question(new QuestionIdentifier(UUID.randomUUID()), topic.getId(), creator,
                sheets.getFirst().getWordings(), Choice.A, image, Instant.now()).approve(Instant.now()));
        List<Question> played = Stream.concat(Stream.of(illustrated), sheets.stream().skip(1)).toList();
        report(ada, illustrated.getId(), finished(games, topic, played, ada, creator));
        workshop.delete(illustrated.getId(), creator);
        await().untilAsserted(() -> assertThat(service.find(illustrated.getId()).orElseThrow().getReports()).singleElement()
                .satisfies(report -> assertThat(report.isOpen()).isFalse()));
        assertThat(trace.kept(List.of(image, "http://media/none"))).containsExactly(image);
    }

    private PlayerIdentifier player() {
        return ModerationFixtures.player(accounts, players);
    }

    private void reportBy(PlayerIdentifier reporter) {
        report(reporter, question, finished(games, topic, sheets, reporter, creator));
    }

    private void report(PlayerIdentifier reporter, QuestionIdentifier of, GameIdentifier game) {
        service.report(reporter, of, game, new QuestionReportReasons(Set.of(QuestionReportReason.ANSWERS)), null, Language.FR);
    }

    private ReportedQuestion reported() {
        return service.find(question).orElseThrow();
    }

    private Question sheet() {
        return workshop.find(question).orElseThrow();
    }

    /** Toutes les réactions inscrites ont été jouées. */
    private void settled() {
        await().until(() -> jdbc.sql("select count(*) from event_publication where completion_date is null").query(Long.class).single() == 0);
    }

    private static void assertRefused(Runnable action, String type) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(Problem.class,
                problem -> assertThat(problem.getBody().getType()).hasToString(type));
    }
}
