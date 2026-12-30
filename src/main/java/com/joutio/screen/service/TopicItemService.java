package com.joutio.screen.service;

import com.joutio.progression.valueobject.UnlockedTitle;
import com.joutio.progression.valueobject.WornTitle;
import com.joutio.screen.view.EquippedTitleItem;
import com.joutio.screen.view.TitleItem;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.SearchText;
import com.joutio.topic.valueobject.TitleTier;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

/** Les sujets et les titres que plusieurs écrans montrent, les sujets lus en une fois. Un sujet disparu n'a pas de nom. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TopicItemService {

    private final TopicService topics;

    public Map<TopicIdentifier, TopicItem> byId(Collection<TopicIdentifier> ids, Language language) {
        return named(ids, language).items();
    }

    public NamedTopics named(Collection<TopicIdentifier> ids, Language language) {
        return new NamedTopics(topics.byId(ids), language);
    }

    /** Les sujets de ces titres, et celui du titre porté. */
    public NamedTopics of(List<UnlockedTitle> titles, @Nullable WornTitle worn, Language language) {
        return named(Stream.concat(
                titles.stream().map(title -> title.topic().getId()),
                Stream.ofNullable(worn).map(WornTitle::topic)).distinct().toList(), language);
    }

    /** Des sujets lus, et les titres qu'ils nomment dans la langue du lecteur. */
    public record NamedTopics(Map<TopicIdentifier, Topic> found, Language language) {

        public Map<TopicIdentifier, TopicItem> items() {
            return found.values().stream()
                    .map(topic -> TopicItem.of(topic, language))
                    .collect(Collectors.toMap(TopicItem::topicId, item -> item));
        }

        public TitleItem title(UnlockedTitle title) {
            TopicIdentifier topic = title.topic().getId();
            return new TitleItem(item(topic), topic, title.tier(), label(topic, title.tier()), title.unlockedAt());
        }

        public @Nullable EquippedTitleItem equipped(@Nullable WornTitle worn) {
            return worn == null ? null
                    : new EquippedTitleItem(item(worn.topic()), worn.topic(), worn.tier(), label(worn.topic(), worn.tier()));
        }

        /** Chaque mot figure dans le titre saisi ou le nom du sujet ; un sujet disparu n'a plus ni l'un ni l'autre. */
        boolean mentions(UnlockedTitle title, List<String> words) {
            TopicItem topic = item(title.topic().getId());
            String label = label(title.topic().getId(), title.tier());
            String read = SearchText.of((label == null ? "" : label) + " " + (topic == null ? "" : topic.name()));
            return words.stream().allMatch(read::contains);
        }

        private @Nullable TopicItem item(TopicIdentifier id) {
            Topic topic = found.get(id);
            return topic == null ? null : TopicItem.of(topic, language);
        }

        private @Nullable String label(TopicIdentifier id, TitleTier tier) {
            Topic topic = found.get(id);
            return topic == null ? null : topic.title(tier, language);
        }
    }
}
