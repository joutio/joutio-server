package com.joutio.topic.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.joutio.TestcontainersConfiguration;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.repository.Questions;
import com.joutio.topic.repository.Topics;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicImage;
import com.joutio.topic.valueobject.TopicImageRole;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.Wording;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;

@Import(TestcontainersConfiguration.class)
@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
class TopicImageUsageServiceTests {

    @Autowired TopicImageUsageService usage;
    @Autowired Topics topics;
    @Autowired Questions questions;

    @Test
    void bannersPictogramsAndQuestionImagesAreUsed() {
        String banner = "http://media/banner-" + UUID.randomUUID();
        String pictogram = "http://media/pictogram-" + UUID.randomUUID();
        String image = "http://media/image-" + UUID.randomUUID();
        PlayerIdentifier creator = new PlayerIdentifier(UUID.randomUUID());
        TopicIdentifier topic = new TopicIdentifier(UUID.randomUUID());
        topics.save(new Topic(topic, creator, Map.of(Language.FR, new TopicName("Images " + topic.id().toString().substring(0, 8))),
                TopicCategory.GENERAL, Instant.now()).official(Map.of(), Set.of(), banner, pictogram));
        questions.save(new Question(new QuestionIdentifier(UUID.randomUUID()), topic, creator, Map.of(Language.FR, new Wording("?", "a", "b", "c", "d", null)), Choice.A, image, Instant.now()));
        assertThat(usage.used(List.of(banner, pictogram, image, "http://media/unused"))).containsExactlyInAnyOrder(banner, pictogram, image);
        assertThat(usage.among(List.of(banner, pictogram, image, "http://media/unused"))).containsExactlyInAnyOrder(
                new TopicImage(banner, topic, TopicImageRole.BANNER), new TopicImage(pictogram, topic, TopicImageRole.PICTOGRAM),
                new TopicImage(image, topic, TopicImageRole.QUESTION));
        // Le compte du créateur emporte son sujet et ses questions ; un autre compte, rien de tout cela.
        assertThat(usage.shownWithout(List.of(banner, pictogram, image), new AccountIdentifier(creator.id()))).isEmpty();
        assertThat(usage.shownWithout(List.of(banner, pictogram, image), new AccountIdentifier(UUID.randomUUID())))
                .containsExactlyInAnyOrder(banner, pictogram, image);
        // La question d'un membre part avec son compte, même dans le sujet d'un autre.
        PlayerIdentifier writer = new PlayerIdentifier(UUID.randomUUID());
        String theirs = "http://media/theirs-" + UUID.randomUUID();
        questions.save(new Question(new QuestionIdentifier(UUID.randomUUID()), topic, writer, Map.of(Language.FR, new Wording("?", "a", "b", "c", "d", null)), Choice.A, theirs, Instant.now()));
        assertThat(usage.shownWithout(List.of(theirs), new AccountIdentifier(writer.id()))).isEmpty();
        assertThat(usage.shownWithout(List.of(theirs), new AccountIdentifier(creator.id()))).isEmpty();
    }
}
