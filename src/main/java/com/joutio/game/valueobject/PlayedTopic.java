package com.joutio.game.valueobject;

import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicName;
import com.joutio.topic.valueobject.TopicTitle;
import java.util.Map;
import java.util.Set;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Le sujet tel qu'il était quand la partie a commencé : ce que ses écrans en montrent, même après sa suppression. */
public record PlayedTopic(TopicIdentifier topicId, Map<Language, TopicName> names, TopicCategory category, @Nullable String bannerUrl,
                          @Nullable String pictogramUrl, boolean official, Set<TopicTitle> titles) implements ValueObject {

    public PlayedTopic {
        names = Map.copyOf(names);
        titles = Set.copyOf(titles);
    }

    public static PlayedTopic of(Topic topic) {
        return new PlayedTopic(topic.getId(), topic.getNames(), topic.getCategory(), topic.getBannerUrl(), topic.getPictogramUrl(),
                topic.isOfficial(), topic.getTitles());
    }

    public String name(Language language) {
        return TopicName.in(names, language);
    }

    public @Nullable String title(TitleTier tier, Language language) {
        return TopicTitle.in(titles, tier, language);
    }
}
