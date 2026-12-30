package com.joutio.topic;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.CreatorStanding;
import com.joutio.topic.valueobject.Difficulty;
import com.joutio.topic.valueobject.Requester;
import com.joutio.topic.valueobject.TopicPlan;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.Wording;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Des sujets et des questions tout faits. */
public final class TopicFixtures {

    private TopicFixtures() {}

    public static Topic topic() {
        return new Topic(new TopicIdentifier(UUID.randomUUID()), new PlayerIdentifier(UUID.randomUUID()),
                Map.of(Language.FR, new TopicName("Histoire")), TopicCategory.HISTORY, Instant.now());
    }

    /** Un brouillon créé comme le fait un joueur, puis nommé et rangé dans un univers. */
    public static TopicIdentifier draft(TopicService topics, PlayerIdentifier creator, String name) {
        TopicIdentifier id = topics.create(creator);
        topics.rename(id, creator, Language.FR, new TopicName(name));
        topics.categorize(id, creator, TopicCategory.GENERAL);
        return id;
    }

    public static Topic published() {
        Topic topic = topic();
        return topic.publish(new Requester(topic.getCreator().getId(), false, false), new CreatorStanding(TopicPlan.FREE, 0), 7, 7, Instant.now());
    }

    /** Une question approuvée, écrite dans les langues demandées. */
    public static Question question(Topic topic, @Nullable Difficulty difficulty, Language... languages) {
        Map<Language, Wording> wordings = new EnumMap<>(Language.class);
        for (Language language : List.of(languages)) {
            wordings.put(language, new Wording("Capitale ?", "Paris", "Lyon", "Lille", "Nice", null));
        }
        return new Question(new QuestionIdentifier(UUID.randomUUID()), topic.getId(), topic.getCreator().getId(), wordings, Choice.A, null,
                Instant.now()).estimate(difficulty).approve(Instant.now());
    }
}
