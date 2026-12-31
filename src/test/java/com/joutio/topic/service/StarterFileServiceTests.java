package com.joutio.topic.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.joutio.TestcontainersConfiguration;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.configuration.TopicProperties;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.Difficulty;
import com.joutio.topic.valueobject.TopicRules;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.test.context.TestPropertySource;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@TestPropertySource(properties = "joutio.topic.starter-files=classpath:seed/topics/**/*.yml")
class StarterFileServiceTests {

    @Autowired StarterFileService files;
    @Autowired StarterTopicService starters;
    @Autowired TopicProperties properties;
    @Autowired TaskScheduler taskScheduler;
    @Autowired TopicService topics;
    @Autowired QuestionService questions;
    @Autowired JdbcClient jdbc;

    /** L'installation du démarrage tourne dans son propre fil. */
    @BeforeEach
    void startupInstalled() {
        await().atMost(Duration.ofMinutes(2)).until(() -> jdbc.sql("select count(*) from starter_topic").query(Long.class).single() >= 103);
    }

    void install(Resource... resources) {
        new StarterFileService(starters, new TopicProperties(resources, properties.imageBaseUrl()), taskScheduler).installAll();
    }

    static Resource file(TopicIdentifier topic, int questions) {
        String content = """
                topic:
                  id: %s
                  names: { fr: Essai }
                  description: Un sujet d'essai
                  category: GENERAL
                  titles: {}
                questions:
                """.formatted(topic.id()) + IntStream.range(0, questions).mapToObj(i -> """
                - text: Question %d ?
                  answers: { A: a, B: b, C: c, D: d }
                  correctAnswer: A
                """.formatted(i)).collect(Collectors.joining());
        return new ByteArrayResource(content.getBytes(StandardCharsets.UTF_8));
    }

    static TopicIdentifier newTopic() {
        return new TopicIdentifier(UUID.randomUUID());
    }

    String everything() {
        return Stream.of("topic", "question", "question_wordings", "topic_titles", "starter_topic")
                .map(table -> jdbc.sql("select coalesce(md5(string_agg(t::text, ',' order by t::text)), '') from " + table + " t").query(String.class).single())
                .collect(Collectors.joining(" "));
    }

    long questionsOf(TopicIdentifier topic) {
        return jdbc.sql("select count(*) from question where topic = ?").param(topic.id()).query(Long.class).single();
    }

    @Test
    void everyStarterTopicIsInstalledAndPlayable() throws IOException {
        long installed = 0;
        for (Resource resource : properties.starterFiles()) {
            var file = tools.jackson.dataformat.yaml.YAMLMapper.shared().readValue(resource.getContentAsByteArray(), StarterFileService.StarterFile.class);
            TopicIdentifier id = new TopicIdentifier(file.topic().id());
            Topic topic = topics.find(id).orElseThrow(() -> new AssertionError(resource.getFilename()));
            assertThat(topic.published()).isTrue();
            assertThat(topic.isOfficial()).isTrue();
            List<Question> drawn = questions.draw(id, List.of(Language.FR), Difficulty.MEDIUM, Set.of());
            assertThat(drawn).hasSize(TopicRules.STANDARD.playableQuestions());
            assertThat(questionsOf(id)).as(resource.getFilename()).isEqualTo(file.questions().size());
            installed += questionsOf(id);
        }
        assertThat(properties.starterFiles()).hasSize(103);
        assertThat(installed).isEqualTo(10_704);
    }

    @Test
    void aSecondStartChangesNothing() {
        String before = everything();
        files.installAll();
        assertThat(everything()).isEqualTo(before);
    }

    /** Le conflit survient au milieu de l'installation, dans un autre service : c'est l'installation entière qui recommence. */
    @Test
    void serversStartingTogetherInstallATopicOnceWithoutAnyRefusal() throws IOException {
        for (int start = 0; start < 5; start++) {
            TopicIdentifier id = newTopic();
            StarterFileService.StarterFile file = tools.jackson.dataformat.yaml.YAMLMapper.shared()
                    .readValue(file(id, 7).getContentAsByteArray(), StarterFileService.StarterFile.class);
            CompletableFuture.allOf(IntStream.range(0, 4).mapToObj(it -> CompletableFuture.runAsync(() -> starters.install(file, id.id().toString())))
                    .toArray(CompletableFuture[]::new)).join();
            assertThat(topics.find(id)).isPresent();
            assertThat(questionsOf(id)).isEqualTo(7);
        }
    }

    @Test
    void aChangedFileOnlyAddsWhatIsNew() {
        TopicIdentifier id = newTopic();
        install(file(id, 7));
        jdbc.sql("update question_wordings set a = 'corrigé' where question_id in (select id from question where topic = ?)").param(id.id()).update();
        install(file(id, 8));
        assertThat(questionsOf(id)).isEqualTo(8);
        assertThat(jdbc.sql("select count(*) from question_wordings w join question q on q.id = w.question_id where q.topic = ? and w.a = 'corrigé'")
                .param(id.id()).query(Long.class).single()).isEqualTo(7);
    }

    @Test
    void aDeletedTopicDoesNotComeBack() {
        TopicIdentifier id = newTopic();
        install(file(id, 7));
        jdbc.sql("delete from question_wordings where question_id in (select id from question where topic = ?)").param(id.id()).update();
        jdbc.sql("delete from question where topic = ?").param(id.id()).update();
        jdbc.sql("delete from topic_names where topic_id = ?").param(id.id()).update();
        jdbc.sql("delete from topic_descriptions where topic_id = ?").param(id.id()).update();
        jdbc.sql("delete from topic_member where topic = ?").param(id.id()).update();
        jdbc.sql("delete from topic where id = ?").param(id.id()).update();
        install(file(id, 8));
        assertThat(topics.find(id)).isEmpty();
        assertThat(questionsOf(id)).isZero();
    }

    @Test
    void aRefusedFileDoesNotStopTheOthers() {
        TopicIdentifier refused = newTopic();
        TopicIdentifier accepted = newTopic();
        install(file(refused, 6), new ByteArrayResource("topic: [".getBytes(StandardCharsets.UTF_8)), file(accepted, 7));
        assertThat(topics.find(refused)).isEmpty();
        assertThat(questionsOf(refused)).isZero();
        assertThat(topics.find(accepted)).isPresent();
    }
}
