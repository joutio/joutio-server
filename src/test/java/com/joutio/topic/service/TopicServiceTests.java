package com.joutio.topic.service;

import static com.joutio.topic.TopicFixtures.question;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.valueobject.Email;
import com.joutio.identity.valueobject.PremiumSource;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.repository.Questions;
import com.joutio.topic.valueobject.ClosureReason;
import com.joutio.topic.valueobject.TeamRole;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicStatus;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
class TopicServiceTests {

    @Autowired TopicService topics;
    @Autowired TopicTeamService team;
    @Autowired TopicFollowService follows;
    @Autowired Questions questions;
    @Autowired AccountService accounts;
    @Autowired JdbcClient jdbc;

    PlayerIdentifier ada;
    PlayerIdentifier bob;

    @BeforeEach
    void players() {
        ada = register();
        bob = register();
    }

    PlayerIdentifier register() {
        PlayerIdentifier player = new PlayerIdentifier(UUID.randomUUID());
        accounts.register(new AccountIdentifier(player.id()), new Email(player.id() + "@joutio.test"), null);
        return player;
    }

    void premium(PlayerIdentifier player) {
        accounts.grantPremium(new AccountIdentifier(player.id()), PremiumSource.MANUAL, null, AccountIdentifier.SYSTEM);
    }

    void losePremium(PlayerIdentifier player) {
        accounts.revokePremium(new AccountIdentifier(player.id()), null, AccountIdentifier.SYSTEM);
    }

    /** Un brouillon avec de quoi être publié. */
    TopicIdentifier draft(PlayerIdentifier creator) {
        TopicIdentifier id = topics.create(creator);
        topics.rename(id, creator, Language.FR, new TopicName("Sujet"));
        topics.categorize(id, creator, TopicCategory.GENERAL);
        for (int i = 0; i < 7; i++) {
            questions.save(question(topics.find(id).orElseThrow(), null, Language.FR));
        }
        return id;
    }

    @Test
    void aTopicIsCreatedWithNothingFilledIn() {
        Topic topic = topics.find(topics.create(ada)).orElseThrow();

        assertThat(topic.getCategory()).isNull();
        assertThat(topic.getStatus()).isEqualTo(TopicStatus.DRAFT);
    }

    TopicStatus status(TopicIdentifier id) {
        return topics.find(id).orElseThrow().getStatus();
    }

    long count(String table, String column, UUID value) {
        return jdbc.sql("select count(*) from " + table + " where " + column + " = ?").param(value).query(Long.class).single();
    }

    static void refused(String type, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(Problem.class, it -> assertThat(it.getBody().getType()).hasToString("urn:joutio:" + type));
    }

    @Test
    void aTopicCreatedByTheStaffIsOfficial() {
        assertThat(topics.find(draft(ada)).orElseThrow().isOfficial()).isFalse();
        accounts.grantStaff(new AccountIdentifier(bob.id()));
        assertThat(topics.find(draft(bob)).orElseThrow().isOfficial()).isTrue();
    }

    @Test
    void twoPublicationsCannotExceedThePlan() throws Exception {
        TopicIdentifier first = draft(ada);
        TopicIdentifier second = draft(ada);
        int refusals = 0;
        try (var devices = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Callable<Void>> publications = List.of(first, second).stream().<Callable<Void>>map(id -> () -> {
                topics.publish(id, ada);
                return null;
            }).toList();
            for (Future<Void> device : devices.invokeAll(publications)) {
                try {
                    device.get();
                } catch (ExecutionException refusal) {
                    assertThat(((Problem) refusal.getCause()).getBody().getType()).hasToString("urn:joutio:topic:quotaExceeded");
                    refusals++;
                }
            }
        }
        assertThat(refusals).isEqualTo(1);
        assertThat(List.of(status(first), status(second))).containsExactlyInAnyOrder(TopicStatus.PUBLISHED, TopicStatus.DRAFT);
    }

    @Test
    void aFreeCreatorOwnsThreeDraftsAndAPremiumOneTwenty() {
        TopicIdentifier first = topics.create(ada);
        topics.create(ada);
        topics.create(ada);
        refused("topic:draftQuotaExceeded", () -> topics.create(ada));
        topics.delete(first, ada);
        topics.create(ada);
        premium(ada);
        for (int i = 3; i < 20; i++) {
            topics.create(ada);
        }
        refused("topic:draftQuotaExceeded", () -> topics.create(ada));
        losePremium(ada);
        assertThat(count("topic", "creator", ada.id())).isEqualTo(20);
    }

    @Test
    void aTopicGoesBackToDraftEvenWhenTheDraftsAreFull() {
        TopicIdentifier published = draft(ada);
        topics.publish(published, ada);
        for (int i = 0; i < 3; i++) {
            topics.create(ada);
        }
        topics.unpublish(published, ada);
        assertThat(status(published)).isEqualTo(TopicStatus.DRAFT);
        refused("topic:draftQuotaExceeded", () -> topics.create(ada));
    }

    @Test
    void theStaffDraftsOfficialTopicsWithoutLimit() {
        accounts.grantStaff(new AccountIdentifier(bob.id()));
        for (int i = 0; i < 4; i++) {
            topics.create(bob);
        }
        assertThat(count("topic", "creator", bob.id())).isEqualTo(4);
    }

    @Test
    void twoCreationsCannotExceedThePlan() throws Exception {
        topics.create(ada);
        topics.create(ada);
        int refusals = 0;
        try (var devices = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<TopicIdentifier> creation = () -> topics.create(ada);
            for (Future<TopicIdentifier> device : devices.invokeAll(List.of(creation, creation))) {
                try {
                    device.get();
                } catch (ExecutionException refusal) {
                    assertThat(((Problem) refusal.getCause()).getBody().getType()).hasToString("urn:joutio:topic:draftQuotaExceeded");
                    refusals++;
                }
            }
        }
        assertThat(refusals).isEqualTo(1);
        assertThat(count("topic", "creator", ada.id())).isEqualTo(3);
    }

    @Test
    void addingAMemberTwiceKeepsOne() throws Exception {
        premium(ada);
        TopicIdentifier id = draft(ada);
        try (var devices = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<Void> invitation = () -> {
                team.add(id, ada, bob, TeamRole.WRITER);
                return null;
            };
            for (Future<Void> device : devices.invokeAll(List.of(invitation, invitation))) {
                device.get();
            }
        }
        assertThat(count("topic_member", "player", bob.id())).isEqualTo(1);
    }

    @Test
    void losingPremiumFreezesThePublishedTopics() {
        premium(ada);
        TopicIdentifier first = draft(ada);
        TopicIdentifier second = draft(ada);
        topics.publish(first, ada);
        topics.publish(second, ada);
        losePremium(ada);
        refused("topic:overQuota", () -> topics.rename(first, ada, Language.FR, new TopicName("Autre")));
        assertThat(status(second)).isEqualTo(TopicStatus.PUBLISHED);
    }

    @Test
    void unpublishingDownToOneThawsThem() {
        premium(ada);
        TopicIdentifier first = draft(ada);
        TopicIdentifier second = draft(ada);
        topics.publish(first, ada);
        topics.publish(second, ada);
        losePremium(ada);
        topics.unpublish(second, ada);
        topics.rename(first, ada, Language.FR, new TopicName("Autre"));
        assertThat(jdbc.sql("select name from topic_names where topic_id = ? and language = 'FR'").param(first.id()).query(String.class).single()).isEqualTo("Autre");
    }

    @Test
    void aDeletedTopicTakesItsQuestionsAndFollows() {
        TopicIdentifier id = draft(ada);
        follows.follow(bob, id);
        topics.delete(id, ada);
        assertThat(topics.find(id)).isEmpty();
        assertThat(count("question", "topic", id.id())).isZero();
        assertThat(count("topic_follow", "topic", id.id())).isZero();
        assertThat(count("topic_member", "topic", id.id())).isZero();
    }

    @Test
    void closingATopicMakesItADraftUntilReopened() {
        PlayerIdentifier staff = register();
        accounts.grantStaff(new AccountIdentifier(staff.id()));
        TopicIdentifier id = draft(ada);
        topics.publish(id, ada);
        topics.close(id, staff, new ClosureReason("Contenu illicite"));
        assertThat(status(id)).isEqualTo(TopicStatus.DRAFT);
        refused("topic:closed", () -> topics.publish(id, ada));
        topics.reopen(id, staff);
        assertThat(status(id)).isEqualTo(TopicStatus.DRAFT);
        topics.publish(id, ada);
        assertThat(status(id)).isEqualTo(TopicStatus.PUBLISHED);
    }

    @Test
    void aPublishedTopicIsFoundByItsNameWithoutAccentsOrCase() {
        TopicIdentifier id = draft(ada);
        String name = "Épopée " + id.id().toString().substring(0, 8);
        topics.rename(id, ada, Language.EN, new TopicName(name));
        assertThat(topics.publishedNamed(name)).isEmpty();
        topics.publish(id, ada);
        assertThat(topics.publishedNamed(name.replace("Épopée", "epopee"))).get().extracting(it -> it.getId()).isEqualTo(id);
    }

    @Test
    void aDeletedCreatorTakesTheirTopics() {
        TopicIdentifier id = draft(ada);
        topics.publish(id, ada);
        accounts.delete(new AccountIdentifier(ada.id()));
        await().atMost(Duration.ofSeconds(5)).until(() -> topics.find(id).isEmpty());
        assertThat(count("question", "topic", id.id())).isZero();
    }

    @Test
    void aDeletedMemberLeavesTheTeam() {
        premium(ada);
        TopicIdentifier id = draft(ada);
        team.add(id, ada, bob, TeamRole.WRITER);
        accounts.delete(new AccountIdentifier(bob.id()));
        await().atMost(Duration.ofSeconds(5)).until(() -> count("topic_member", "player", bob.id()) == 0);
        assertThat(topics.find(id)).isPresent();
    }
}
