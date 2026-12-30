package com.joutio.topic.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.StarterTopic;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.configuration.TopicProperties;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.StarterTopicIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.repository.Questions;
import com.joutio.topic.repository.StarterTopics;
import com.joutio.topic.repository.Topics;
import com.joutio.topic.service.StarterFileService.StarterFile;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.TopicDescription;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicPlan;
import com.joutio.topic.valueobject.TopicTitle;
import com.joutio.topic.valueobject.Wording;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

/** Deux instances qui démarrent ensemble installent les mêmes fichiers : la seconde recommence et n'a plus rien à ajouter. */
@Service
@Transactional
@Retryable(includes = {TransientDataAccessException.class, DataIntegrityViolationException.class}, delay = 20, jitter = 10)
@RequiredArgsConstructor
class StarterTopicService {

    private static final PlayerIdentifier JOUTIO = new PlayerIdentifier(AccountIdentifier.SYSTEM.id());

    private final StarterTopics starters;
    private final Topics topics;
    private final Questions questions;
    private final QuestionService questionService;
    private final TopicProperties properties;
    private final Clock clock;

    @Transactional(readOnly = true)
    boolean installed(String checksum) {
        return starters.existsByChecksum(checksum);
    }

    /** Crée le sujet et ses questions ; si le fichier a changé depuis, ajoute seulement les questions et les traductions nouvelles. */
    void install(StarterFile file, String checksum) {
        TopicIdentifier id = new TopicIdentifier(file.topic().id());
        Instant now = clock.instant();
        Optional<StarterTopic> known = starters.findById(new StarterTopicIdentifier(id.id()));
        starters.save(known.map(it -> it.installed(checksum)).orElseGet(() -> new StarterTopic(new StarterTopicIdentifier(id.id()), checksum)));
        if (known.isPresent() && topics.findById(id).isEmpty()) {
            return;
        }
        Topic topic = topics.findById(id).orElseGet(() -> topics.save(topic(id, file.topic(), now)));
        for (StarterFile.Item item : file.questions()) {
            QuestionIdentifier question = identifier(id, item);
            questions.save(questions.findById(question)
                    .map(it -> it.translate(wordings(item)))
                    .orElseGet(() -> new Question(question, id, JOUTIO, wordings(item), item.correctAnswer(), image(item.imageUrl()), now)
                            .estimate(item.difficulty()).approve(now)));
        }
        if (known.isEmpty()) {
            Requester joutio = new Requester(JOUTIO, true, false);
            CreatorStanding standing = new CreatorStanding(TopicPlan.FREE, 0);
            topics.save(topic.publish(joutio, standing, questionService.playable(id), file.questions().size(), now));
        }
    }

    /** Le même énoncé avec la même image est la même question, à chaque démarrage. */
    private static QuestionIdentifier identifier(TopicIdentifier topic, StarterFile.Item item) {
        return new QuestionIdentifier(UUID.nameUUIDFromBytes((topic.id() + "\n" + item.text() + "\n" + item.imageUrl()).getBytes(StandardCharsets.UTF_8)));
    }

    private Topic topic(TopicIdentifier id, StarterFile.Subject subject, Instant now) {
        Map<Language, TopicName> names = new EnumMap<>(Language.class);
        subject.names().forEach((language, name) -> names.put(language, new TopicName(name)));
        Set<TopicTitle> titles = subject.titles().entrySet().stream()
                .flatMap(byLanguage -> byLanguage.getValue().entrySet().stream()
                        .map(title -> new TopicTitle(byLanguage.getKey(), title.getKey(), title.getValue())))
                .collect(Collectors.toSet());
        return new Topic(id, JOUTIO, names, subject.category(), now)
                .official(Map.of(Language.FR, new TopicDescription(subject.description())), titles, image(subject.bannerUrl()), image(subject.pictogramUrl()));
    }

    private static Map<Language, Wording> wordings(StarterFile.Item item) {
        Map<Language, Wording> wordings = new EnumMap<>(Language.class);
        wordings.put(Language.FR, wording(item.text(), item.answers()));
        if (item.translations() != null) {
            item.translations().forEach((language, it) -> wordings.put(language, wording(it.text(), it.answers())));
        }
        return wordings;
    }

    private static Wording wording(String text, Map<Choice, String> answers) {
        return new Wording(text, answers.get(Choice.A), answers.get(Choice.B), answers.get(Choice.C), answers.get(Choice.D), null);
    }

    private @Nullable String image(@Nullable String path) {
        return path == null || path.startsWith("http") ? path : properties.imageBaseUrl() + path;
    }
}
