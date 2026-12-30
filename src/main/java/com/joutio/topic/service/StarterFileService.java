package com.joutio.topic.service;

import com.joutio.shared.valueobject.Language;
import com.joutio.topic.configuration.TopicProperties;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.Difficulty;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.valueobject.TopicCategory;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.core.io.Resource;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.util.DigestUtils;
import tools.jackson.dataformat.yaml.YAMLMapper;

/** Installe les sujets de départ une fois l'application prête, l'un après l'autre : un fichier refusé n'arrête pas les suivants. */
@Slf4j
@Service
@RequiredArgsConstructor
class StarterFileService {

    record StarterFile(Subject topic, List<Item> questions) {

        record Subject(UUID id, Map<Language, String> names, String description, TopicCategory category, @Nullable String bannerUrl,
                       @Nullable String pictogramUrl, Map<Language, Map<TitleTier, String>> titles) {}

        record Item(String text, Map<Choice, String> answers, Choice correctAnswer, @Nullable Map<Language, Translation> translations,
                    @Nullable String imageUrl, @Nullable Difficulty difficulty) {}

        record Translation(String text, Map<Choice, String> answers) {}
    }

    private final StarterTopicService starters;
    private final TopicProperties properties;
    private final TaskScheduler taskScheduler;

    @DomainEventHandler
    void on(ApplicationReadyEvent ready) {
        taskScheduler.schedule(this::installAll, Instant.now());
    }

    void installAll() {
        Stream.of(properties.starterFiles()).forEach(this::install);
    }

    private void install(Resource file) {
        try {
            byte[] content = file.getContentAsByteArray();
            String checksum = DigestUtils.md5DigestAsHex(content);
            if (!starters.installed(checksum)) {
                starters.install(YAMLMapper.shared().readValue(content, StarterFile.class), checksum);
            }
        } catch (IOException | RuntimeException refused) {
            log.error("Starter topic {} not installed", file.getFilename(), refused);
        }
    }
}
