package com.joutio.topic.service;

import static com.joutio.topic.TopicFixtures.question;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.topic.TopicFixtures;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.event.TopicPlayed;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.identifier.TopicPlayIdentifier;
import com.joutio.topic.repository.Questions;
import com.joutio.topic.repository.TopicPlays;
import com.joutio.topic.repository.Topics;
import com.joutio.topic.valueobject.AnsweredQuestion;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.moments.DayHasPassed;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.transaction.support.TransactionTemplate;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
class TopicPlayServiceTests {

    record Played(TopicPlayIdentifier play, TopicIdentifier topic, Instant endedAt, List<AnsweredQuestion> answers) implements TopicPlayed {}

    @Autowired TopicPlayService service;
    @Autowired Topics topics;
    @Autowired Questions questions;
    @Autowired TopicPlays plays;
    @Autowired ApplicationEventPublisher events;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcClient jdbc;

    Topic topic;
    QuestionIdentifier asked;

    @BeforeEach
    void topicWithAQuestion() {
        topic = topics.save(TopicFixtures.published());
        asked = questions.save(question(topic, null)).getId();
    }

    Played game(Instant endedAt) {
        return new Played(new TopicPlayIdentifier(UUID.randomUUID()), topic.getId(), endedAt, List.of(new AnsweredQuestion(asked, 2, 1)));
    }

    /** Comme le fait le module qui fait jouer : dans sa transaction. */
    void end(Played game) {
        transactions.executeWithoutResult(it -> events.publishEvent(game));
    }

    int played() {
        return topics.findById(topic.getId()).orElseThrow().getPlays();
    }

    int answers() {
        return questions.findById(asked).orElseThrow().getAnswers();
    }

    void allReactionsDone() {
        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc
                .sql("select count(*) from event_publication where completion_date is null").query(Long.class).single() == 0);
    }

    @Test
    void aGameCountsOnce() {
        Played game = game(Instant.now());
        end(game);
        allReactionsDone();
        end(game);
        allReactionsDone();
        assertThat(played()).isEqualTo(1);
        assertThat(answers()).isEqualTo(2);
    }

    @Test
    void twoGamesEndingTogetherBothCount() {
        transactions.executeWithoutResult(it -> {
            events.publishEvent(game(Instant.now()));
            events.publishEvent(game(Instant.now()));
        });
        allReactionsDone();
        assertThat(played()).isEqualTo(2);
        assertThat(answers()).isEqualTo(4);
    }

    @Test
    void aDeletedTopicIgnoresItsGames() {
        Played game = game(Instant.now());
        jdbc.sql("delete from topic_names where topic_id = ?").param(topic.getId().id()).update();
        jdbc.sql("delete from topic_member where topic = ?").param(topic.getId().id()).update();
        jdbc.sql("delete from topic where id = ?").param(topic.getId().id()).update();
        end(game);
        allReactionsDone();
        assertThat(plays.existsById(game.play())).isFalse();
        assertThat(answers()).isZero();
    }

    @Test
    void oldPlaysAreForgottenButStayCounted() {
        Played old = game(Instant.now().minus(Duration.ofDays(3)));
        Played recent = game(Instant.now().minus(Duration.ofDays(1)));
        end(old);
        end(recent);
        allReactionsDone();
        service.on(DayHasPassed.of(LocalDate.now()));
        assertThat(plays.existsById(old.play())).isFalse();
        assertThat(plays.existsById(recent.play())).isTrue();
        assertThat(played()).isEqualTo(2);
    }
}
