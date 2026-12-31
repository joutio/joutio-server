package com.joutio.screen.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.PlayerRating;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.progression.service.PlayerStatisticsService;
import com.joutio.screen.view.FollowedTopicsScreen;
import com.joutio.screen.view.HomeScreen;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.service.TopicPlayService;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicFilter;
import com.joutio.topic.valueobject.TopicOrder;
import com.joutio.topic.valueobject.TopicScope;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

/** L'Accueil et son onglet Suivis. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class HomeScreenService {

    private static final int RAIL = 10;

    private final PlayerService players;
    private final AccountService accounts;
    private final PlayerRatingService ratings;
    private final PlayerStatisticsService statistics;
    private final TopicService topics;
    private final TopicPlayService plays;

    public HomeScreen home(PlayerIdentifier me) {
        Optional<Player> player = players.find(me);
        Language language = player.map(Player::getLanguage).orElse(Language.FR);
        PlayerRating rating = ratings.of(me);
        TopicFilter all = new TopicFilter(TopicScope.ALL, me, "", Set.of());
        return new HomeScreen(
                player.map(found -> found.getPseudonym().pseudonym()).orElse(null),
                accounts.premium(new AccountIdentifier(me.id())),
                rating.getRatedGames() > 0 ? rating.getRating() : null,
                statistics.dayStreak(me),
                items(plays.trending(RAIL), language),
                items(topics.catalog(all, TopicOrder.RECENT, PageRequest.of(0, RAIL)).getContent(), language));
    }

    public FollowedTopicsScreen followed(PlayerIdentifier me, Set<TopicCategory> categories, int page, int size) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        Map<TopicCategory, Long> counts = topics.categories(new TopicFilter(TopicScope.FOLLOWED, me, "", Set.of()));
        List<FollowedTopicsScreen.Universe> universes = counts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(count -> new FollowedTopicsScreen.Universe(count.getKey(), count.getValue()))
                .toList();
        return new FollowedTopicsScreen(
                universes,
                universes.stream().mapToLong(FollowedTopicsScreen.Universe::count).sum(),
                SearchResponse.of(
                        topics.catalog(new TopicFilter(TopicScope.FOLLOWED, me, "", categories), TopicOrder.NAME, PageRequest.of(page, size)),
                        topic -> TopicItem.of(topic, language)));
    }

    private static List<TopicItem> items(List<Topic> topics, Language language) {
        return topics.stream().map(topic -> TopicItem.of(topic, language)).toList();
    }
}
