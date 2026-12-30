package com.joutio.screen.view;

import com.joutio.game.valueobject.PlayedTopic;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TopicCategory;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/** Un sujet tel qu'un écran le montre, son nom dans la langue du lecteur. Un brouillon sans univers a le visuel général. */
public record TopicItem(TopicIdentifier topicId, String name, TopicCategory category, @Nullable String bannerUrl,
                        @Nullable String pictogramUrl, boolean official) {

    public static TopicItem of(PlayedTopic topic, Language language) {
        return new TopicItem(topic.topicId(), topic.name(language), topic.category(), topic.bannerUrl(), topic.pictogramUrl(),
                topic.official());
    }

    public static TopicItem of(Topic topic, Language language) {
        return new TopicItem(topic.getId(), topic.name(language), Objects.requireNonNullElse(topic.getCategory(), TopicCategory.GENERAL),
                topic.getBannerUrl(), topic.getPictogramUrl(), topic.isOfficial());
    }
}
