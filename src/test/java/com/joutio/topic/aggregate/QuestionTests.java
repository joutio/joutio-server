package com.joutio.topic.aggregate;

import com.joutio.identity.identifier.AccountIdentifier;
import static com.joutio.topic.TopicFixtures.question;
import static com.joutio.topic.TopicFixtures.topic;
import static com.joutio.topic.aggregate.TopicTests.NOW;
import static com.joutio.topic.aggregate.TopicTests.owner;
import static com.joutio.topic.aggregate.TopicTests.premiumOwner;
import static com.joutio.topic.aggregate.TopicTests.publish;
import static com.joutio.topic.aggregate.TopicTests.refused;
import static com.joutio.topic.aggregate.TopicTests.staff;
import static com.joutio.topic.aggregate.TopicTests.stranger;
import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.event.QuestionEvent.QuestionArchived;
import com.joutio.topic.event.QuestionEvent.QuestionContentUpdated;
import com.joutio.topic.event.QuestionEvent.QuestionCreated;
import com.joutio.topic.event.QuestionEvent.QuestionDeleted;
import com.joutio.topic.event.QuestionEvent.QuestionDifficultyUpdated;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.Difficulty;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.SuspensionReason;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicPlan;
import com.joutio.topic.valueobject.Wording;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

/** Une ligne du tableau des actions par test, refus compris. */
class QuestionTests {

    static final CreatorStanding FREE = new CreatorStanding(TopicPlan.FREE, 0);
    static final CreatorStanding OVER_QUOTA = new CreatorStanding(TopicPlan.FREE, 2);
    static final Wording CORRECTED = new Wording("Capitale corrigée ?", "Paris", "Lyon", "Lille", "Nice", null);

    final Topic topic = topic();
    final Requester manager = owner(topic);
    final Requester writer = new Requester(new PlayerIdentifier(UUID.randomUUID()), false, false);

    @BeforeEach
    void aWriterJoins() {
        topic.addMember(premiumOwner(topic), writer.player(), TeamRole.WRITER, false, NOW);
    }

    Question proposal(Requester author) {
        return new Question(new QuestionIdentifier(UUID.randomUUID()), topic.getId(), author.player(), Map.of(Language.FR, CORRECTED),
                Choice.A, null, NOW).submit(author, topic, FREE, 0);
    }

    /** La question du rédacteur, amenée dans un statut. */
    Question in(QuestionStatus status) {
        Question question = proposal(writer);
        switch (status) {
            case PENDING -> { }
            case APPROVED -> question.approve(manager, topic, NOW);
            case REJECTED -> question.reject(manager, topic, "motif", NOW);
            case SUSPENDED -> question.approve(manager, topic, NOW).suspend(staff(), SuspensionReason.MANUAL, "note", NOW);
            case ARCHIVED -> question.archive(manager, topic, "note", NOW);
        }
        return question;
    }

    static List<Object> events(Question question) {
        return List.copyOf((Collection<Object>) ReflectionTestUtils.invokeMethod(question, "domainEvents"));
    }

    static Question unchanged(Question question, Runnable action) {
        int before = events(question).size();
        action.run();
        assertThat(events(question)).hasSize(before);
        return question;
    }

    @Test
    void aMemberProposesAPendingQuestion() {
        Question question = proposal(writer);
        assertThat(question.getStatus()).isEqualTo(QuestionStatus.PENDING);
        assertThat(events(question)).containsExactly(new QuestionCreated(question.getId(), topic.getId()));
        refused("topic:notOwner", () -> proposal(stranger()));
    }

    @Test
    void aProposalNeedsRoomInTheTopic() {
        Question question = question(topic, null, Language.FR);
        refused("question:quotaExceeded", () -> question.submit(writer, topic, FREE, 30));
        question.submit(writer, topic, new CreatorStanding(TopicPlan.PREMIUM, 0), 149);
        refused("question:quotaExceeded", () -> question.submit(writer, topic, new CreatorStanding(TopicPlan.PREMIUM, 0), 150));
        question.submit(staff(), topic, FREE, 30);
        publish(topic, manager, 0, 7);
        refused("topic:overQuota", () -> question.submit(writer, topic, OVER_QUOTA, 0));
    }

    @Test
    void theTopicOfJoutioHasNoCap() {
        Topic joutio = new Topic(topic.getId(), new PlayerIdentifier(AccountIdentifier.SYSTEM.id()), topic.getNames(), topic.getCategory(), NOW);
        question(joutio, null, Language.FR).submit(new Requester(new PlayerIdentifier(AccountIdentifier.SYSTEM.id()), false, false), joutio, FREE, 500);
    }

    @Test
    void theManagerAndTheAuthorOfAPendingOrRejectedQuestionCorrectIt() {
        for (QuestionStatus status : new QuestionStatus[] {QuestionStatus.PENDING, QuestionStatus.REJECTED}) {
            Question question = in(status).reword(writer, topic, FREE, Language.EN, CORRECTED, NOW).correct(writer, topic, FREE, Choice.B, NOW)
                    .illustrate(writer, topic, FREE, "http://image", NOW);
            assertThat(question.getStatus()).isEqualTo(status);
            assertThat(question.getWordings()).containsKey(Language.EN);
            assertThat(question.getCorrect()).isEqualTo(Choice.B);
            assertThat(question.getImageUrl()).isEqualTo("http://image");
            unchanged(question, () -> question.reword(manager, topic, FREE, Language.EN, CORRECTED, NOW).correct(manager, topic, FREE, Choice.B, NOW)
                    .illustrate(manager, topic, FREE, "http://image", NOW));
            question.illustrate(manager, topic, FREE, null, NOW);
            assertThat(question.getImageUrl()).isNull();
        }
        Question added = in(QuestionStatus.APPROVED).reword(manager, topic, FREE, Language.EN, CORRECTED, NOW);
        assertThat(events(added)).last().isEqualTo(new QuestionContentUpdated(added.getId(), topic.getId()));
    }

    @Test
    void anAuthorCannotEditAnApprovedQuestion() {
        Question question = in(QuestionStatus.APPROVED);
        refused("topic:notOwner", () -> question.reword(writer, topic, FREE, Language.EN, CORRECTED, NOW));
        refused("topic:notOwner", () -> question.correct(writer, topic, FREE, Choice.B, NOW));
        refused("topic:notOwner", () -> question.illustrate(writer, topic, FREE, "http://image", NOW));
        refused("topic:notOwner", () -> in(QuestionStatus.PENDING).reword(stranger(), topic, FREE, Language.EN, CORRECTED, NOW));
    }

    @Test
    void aFrozenTopicRefusesCorrectionsExceptFromTheStaff() {
        Question question = in(QuestionStatus.PENDING);
        publish(topic, manager, 0, 7);
        refused("topic:overQuota", () -> question.reword(manager, topic, OVER_QUOTA, Language.EN, CORRECTED, NOW));
        refused("topic:overQuota", () -> question.correct(manager, topic, OVER_QUOTA, Choice.B, NOW));
        refused("topic:overQuota", () -> question.illustrate(manager, topic, OVER_QUOTA, "http://image", NOW));
        question.correct(staff(), topic, OVER_QUOTA, Choice.B, NOW);
    }

    @Test
    void theManagerApprovesWhatIsNeitherArchivedNorApproved() {
        for (QuestionStatus status : new QuestionStatus[] {QuestionStatus.PENDING, QuestionStatus.REJECTED, QuestionStatus.SUSPENDED}) {
            Question question = in(status).approve(manager, topic, NOW);
            assertThat(question.getStatus()).isEqualTo(QuestionStatus.APPROVED);
            assertThat(question.getRejectionReason()).isNull();
            assertThat(question.getSuspensionReason()).isNull();
        }
        refused("question:notFound", () -> in(QuestionStatus.ARCHIVED).approve(manager, topic, NOW));
        refused("question:alreadyApproved", () -> in(QuestionStatus.APPROVED).approve(manager, topic, NOW));
        refused("topic:notOwner", () -> in(QuestionStatus.PENDING).approve(writer, topic, NOW));
    }

    @Test
    void theManagerRejectsWithAReason() {
        for (QuestionStatus status : new QuestionStatus[] {QuestionStatus.PENDING, QuestionStatus.APPROVED, QuestionStatus.SUSPENDED,
                QuestionStatus.ARCHIVED}) {
            Question question = in(status).reject(manager, topic, "Hors sujet", NOW);
            assertThat(question.getStatus()).isEqualTo(QuestionStatus.REJECTED);
            assertThat(question.getRejectionReason()).isEqualTo("Hors sujet");
        }
        refused("question:alreadyRejected", () -> in(QuestionStatus.REJECTED).reject(manager, topic, "motif", NOW));
        refused("topic:notOwner", () -> in(QuestionStatus.PENDING).reject(writer, topic, "motif", NOW));
    }

    @Test
    void theAuthorOrTheManagerSubmitsARejectedQuestionAgain() {
        for (Requester by : new Requester[] {writer, manager}) {
            Question question = in(QuestionStatus.REJECTED).resubmit(by, topic, FREE, 0, NOW);
            assertThat(question.getStatus()).isEqualTo(QuestionStatus.PENDING);
            assertThat(question.getRejectionReason()).isNull();
        }
        Question rejected = in(QuestionStatus.REJECTED);
        refused("question:quotaExceeded", () -> rejected.resubmit(writer, topic, FREE, 30, NOW));
        Question pending = in(QuestionStatus.PENDING);
        unchanged(pending, () -> pending.resubmit(writer, topic, FREE, 0, NOW));
        refused("topic:notOwner", () -> in(QuestionStatus.REJECTED).resubmit(stranger(), topic, FREE, 0, NOW));
    }

    @Test
    void onlyTheStaffSuspendsAnApprovedQuestion() {
        Question question = in(QuestionStatus.APPROVED);
        refused("topic:notOwner", () -> question.suspend(manager, SuspensionReason.MANUAL, null, NOW));
        question.suspend(staff(), SuspensionReason.MANUAL, "note", NOW);
        assertThat(question.getStatus()).isEqualTo(QuestionStatus.SUSPENDED);
        assertThat(question.getSuspensionReason()).isEqualTo(SuspensionReason.MANUAL);
        assertThat(question.getSuspendedAt()).isEqualTo(NOW);
        Question pending = in(QuestionStatus.PENDING);
        unchanged(pending, () -> pending.suspend(staff(), SuspensionReason.MANUAL, null, NOW));
    }

    @Test
    void theManagerReinstatesASuspendedQuestion() {
        Question question = in(QuestionStatus.SUSPENDED);
        refused("topic:notOwner", () -> question.reinstate(writer, topic, NOW));
        assertThat(question.reinstate(manager, topic, NOW).getStatus()).isEqualTo(QuestionStatus.APPROVED);
        assertThat(question.getReinstatedAt()).isEqualTo(NOW);
        unchanged(question, () -> question.reinstate(manager, topic, NOW));
    }

    @Test
    void theManagerOrTheAuthorArchives() {
        for (QuestionStatus status : new QuestionStatus[] {QuestionStatus.PENDING, QuestionStatus.APPROVED, QuestionStatus.SUSPENDED,
                QuestionStatus.REJECTED}) {
            Question question = in(status).archive(manager, topic, "note", NOW);
            assertThat(question.getStatus()).isEqualTo(QuestionStatus.ARCHIVED);
            assertThat(events(question)).last()
                    .isEqualTo(new QuestionArchived(question.getId(), topic.getId(), status == QuestionStatus.APPROVED));
        }
        assertThat(in(QuestionStatus.PENDING).archive(writer, topic, null, NOW).getStatus()).isEqualTo(QuestionStatus.ARCHIVED);
        Question archived = in(QuestionStatus.ARCHIVED);
        unchanged(archived, () -> archived.archive(manager, topic, null, NOW));
        refused("topic:notOwner", () -> in(QuestionStatus.APPROVED).archive(writer, topic, null, NOW));
        refused("topic:notOwner", () -> in(QuestionStatus.PENDING).archive(stranger(), topic, null, NOW));
    }

    @Test
    void theManagerRestoresAnArchivedQuestionWhenThereIsRoom() {
        Question question = in(QuestionStatus.ARCHIVED);
        refused("topic:notOwner", () -> question.restore(writer, topic, FREE, 0, NOW));
        refused("question:quotaExceeded", () -> question.restore(manager, topic, FREE, 30, NOW));
        assertThat(question.restore(manager, topic, FREE, 29, NOW).getStatus()).isEqualTo(QuestionStatus.PENDING);
        assertThat(question.getRestoredAt()).isEqualTo(NOW);
        assertThat(question.getArchivedAt()).isNull();
        unchanged(question, () -> question.restore(manager, topic, FREE, 0, NOW));
    }

    @Test
    void theManagerOrTheAuthorDeletes() {
        for (QuestionStatus status : QuestionStatus.values()) {
            Question question = in(status).delete(manager, topic);
            assertThat(events(question)).last()
                    .isEqualTo(new QuestionDeleted(question.getId(), topic.getId(), status == QuestionStatus.APPROVED));
        }
        in(QuestionStatus.REJECTED).delete(writer, topic);
        refused("topic:notOwner", () -> in(QuestionStatus.APPROVED).delete(writer, topic));
        refused("topic:notOwner", () -> in(QuestionStatus.PENDING).delete(stranger(), topic));
    }

    @Test
    void theSheetIsOpenToTheAuthorAndTheManagers() {
        Question question = in(QuestionStatus.APPROVED);
        question.requireReadable(writer, topic);
        question.requireReadable(manager, topic);
        refused("topic:notOwner", () -> proposal(manager).requireReadable(writer, topic));
    }

    @Test
    void theDifficultyComesFromAtLeastTenAnswers() {
        Question question = question(topic, Difficulty.HARD).answered(9, 9);
        assertThat(question.getDifficulty()).isEqualTo(Difficulty.HARD);
        assertThat(events(question)).isEmpty();
        assertThat(question.answered(1, 1).getDifficulty()).isEqualTo(Difficulty.EASY);
        assertThat(events(question)).containsExactly(new QuestionDifficultyUpdated(question.getId(), topic.getId()));
        unchanged(question, () -> question.answered(1, 1));
    }

    @ParameterizedTest
    @CsvSource({"80,EASY", "79,MEDIUM", "60,MEDIUM", "59,HARD", "40,HARD", "39,EXPERT"})
    void theDifficultyFollowsTheSuccessRate(int correct, Difficulty expected) {
        assertThat(question(topic, null).answered(100, correct).getDifficulty()).isEqualTo(expected);
    }

    @Test
    void anOlderCountIsIgnored() {
        Question question = in(QuestionStatus.APPROVED);

        question.countReports(2, 5).countReports(3, 4);

        assertThat(question.getOpenReports()).isEqualTo(2);
    }

    @Test
    void theReportsBeforeTheLastReinstatementNoLongerSuspend() {
        Question question = in(QuestionStatus.SUSPENDED).reinstate(manager, topic, NOW);
        PlayerIdentifier system = new PlayerIdentifier(UUID.randomUUID());

        question.suspendReported(system, "seuil", NOW.minusSeconds(1), NOW);
        assertThat(question.getStatus()).isEqualTo(QuestionStatus.APPROVED);

        question.suspendReported(system, "seuil", NOW.plusSeconds(1), NOW.plusSeconds(1));
        assertThat(question.getStatus()).isEqualTo(QuestionStatus.SUSPENDED);
        assertThat(question.getSuspensionReason()).isEqualTo(SuspensionReason.AUTO_REPORT_THRESHOLD);
    }
}
