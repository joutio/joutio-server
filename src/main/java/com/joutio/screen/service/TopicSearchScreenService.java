package com.joutio.screen.service;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.player.valueobject.PlayerFilter;
import com.joutio.screen.view.SearchScreen;
import com.joutio.screen.view.TopicItem;
import com.joutio.screen.view.TopicsScreen;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicFilter;
import com.joutio.topic.valueobject.TopicOrder;
import com.joutio.topic.valueobject.TopicScope;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

/** Les écrans où l'on cherche : Sujets et Recherche. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TopicSearchScreenService {

    private static final int FOUND = 12;

    private final TopicService topics;
    private final PlayerService players;
    private final PlayerRowService rows;

    public TopicsScreen topics(PlayerIdentifier me, TopicScope scope, String text, Set<TopicCategory> categories, TopicOrder order,
                               int page, int size) {
        Language language = language(me);
        TopicFilter filter = new TopicFilter(scope, me, text, categories);
        return new TopicsScreen(
                TopicsScreen.Universe.of(topics.categories(filter)),
                SearchResponse.of(topics.catalog(filter, order, PageRequest.of(page, size)), topic -> TopicItem.of(topic, language)));
    }

    public SearchScreen search(PlayerIdentifier me, String text) {
        Language language = language(me);
        List<TopicItem> found = topics
                .catalog(new TopicFilter(TopicScope.ALL, me, text, Set.of()), TopicOrder.POPULAR, PageRequest.of(0, FOUND))
                .stream()
                .map(topic -> TopicItem.of(topic, language))
                .toList();
        return new SearchScreen(found, rows.of(players.search(new PlayerFilter(text), FOUND).stream().map(Player::getId).toList()));
    }

    private Language language(PlayerIdentifier me) {
        return players.find(me).map(Player::getLanguage).orElse(Language.FR);
    }
}
