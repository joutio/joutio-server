package com.joutio.topic.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.shared.valueobject.Language;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.Difficulty;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** Les règles de contenu des sujets de départ, lues dans les fichiers. */
class StarterContentTests {

    static Map<String, StarterFileService.StarterFile> files = new java.util.TreeMap<>();

    @BeforeAll
    static void read() throws IOException {
        for (Resource resource : new PathMatchingResourcePatternResolver().getResources("classpath:seed/topics/**/*.yml")) {
            files.put(resource.getFilename(), YAMLMapper.shared().readValue(resource.getContentAsByteArray(), StarterFileService.StarterFile.class));
        }
        assertThat(files).hasSize(103);
    }

    @Test
    void everyTopicBalancesItsCorrectAnswers() {
        files.forEach((name, file) -> {
            Map<Choice, Integer> counts = new EnumMap<>(Choice.class);
            List.of(Choice.values()).forEach(choice -> counts.put(choice, 0));
            file.questions().forEach(it -> counts.merge(it.correctAnswer(), 1, Integer::sum));
            var summary = counts.values().stream().mapToInt(Integer::intValue).summaryStatistics();
            assertThat(summary.getMax() - summary.getMin()).as(name + " " + counts).isLessThanOrEqualTo(1);
        });
    }

    @Test
    void everyQuestionIsTranslatedIntoEnglish() {
        files.forEach((name, file) -> {
            // L'orthographe française ne se traduit pas.
            if (!name.equals("orthographe-grammaire.yml")) {
                assertThat(file.questions()).as(name).allSatisfy(it -> assertThat(it.translations()).containsKey(Language.EN));
            }
        });
    }

    @Test
    void noTwoTopicsShareABanner() {
        assertThat(files.values().stream().map(it -> it.topic().bannerUrl()).filter(Objects::nonNull).toList()).doesNotHaveDuplicates();
    }

    @Test
    void theStartingDifficultiesAreBalanced() {
        files.forEach((name, file) -> {
            Map<Difficulty, Integer> counts = new EnumMap<>(Difficulty.class);
            List.of(Difficulty.values()).forEach(level -> counts.put(level, 0));
            assertThat(file.questions()).as(name).allSatisfy(it -> assertThat(it.difficulty()).isNotNull());
            file.questions().forEach(it -> counts.merge(it.difficulty(), 1, Integer::sum));
            int total = file.questions().size();
            boolean even = counts.values().stream().allMatch(it -> Math.abs(it - total * 0.25) <= 1);
            boolean harder = Map.of(Difficulty.EASY, 0.10, Difficulty.MEDIUM, 0.20, Difficulty.HARD, 0.35, Difficulty.EXPERT, 0.35).entrySet().stream()
                    .allMatch(it -> Math.abs(counts.get(it.getKey()) - total * it.getValue()) <= 3);
            assertThat(even || harder).as(name + " " + counts).isTrue();
        });
    }

    @Test
    void aQuestionIsWrittenOnceInItsTopic() {
        files.forEach((name, file) -> assertThat(file.questions().stream().map(it -> it.text() + "\n" + it.imageUrl()).toList())
                .as(name).doesNotHaveDuplicates());
    }
}
