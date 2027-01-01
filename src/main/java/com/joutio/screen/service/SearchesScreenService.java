package com.joutio.screen.service;

import com.joutio.matchmaking.aggregate.Matchmaking;
import com.joutio.matchmaking.service.MatchmakingService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.PlayerRating;
import com.joutio.progression.aggregate.PlayerStatistics;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.progression.service.PlayerStatisticsService;
import com.joutio.screen.view.DuelPlayerCard;
import com.joutio.screen.view.SearchesScreen;
import com.joutio.screen.view.SearchesScreen.SearchItem;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.service.TopicPlayService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Qui cherche un adversaire en ce moment, quel que soit le sujet. Un joueur effacé n'a pas de carte. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SearchesScreenService {

    private static final int SEARCHES = 20;
    private static final int TOPICS = 6;

    private final MatchmakingService matchmakings;
    private final PlayerService players;
    private final PlayerRatingService ratings;
    private final PlayerStatisticsService statistics;
    private final DuelPlayerService duelPlayers;
    private final TopicPlayService plays;

    public SearchesScreen searches(PlayerIdentifier me) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        PlayerRating mine = ratings.of(me);
        List<Matchmaking> open = matchmakings.open(me, SEARCHES);
        Map<PlayerIdentifier, DuelPlayerCard> cards = duelPlayers.cards(open.stream().map(search -> search.getPlayer().getId()).distinct().toList());
        return new SearchesScreen(
                open.stream()
                        .filter(search -> cards.containsKey(search.getPlayer().getId()))
                        .map(search -> item(search, cards.get(search.getPlayer().getId()), mine, language))
                        .toList(),
                plays.trending(TOPICS).stream().map(topic -> TopicItem.of(topic, language)).toList());
    }

    private SearchItem item(Matchmaking search, DuelPlayerCard card, PlayerRating mine, Language language) {
        PlayerIdentifier player = search.getPlayer().getId();
        PlayerStatistics record = statistics.of(player);
        return new SearchItem(search.getId(), card, duelPlayers.title(player, language),
                search.playedTopic() == null ? null : TopicItem.of(search.playedTopic(), language),
                record.getWins(), record.duels(), mine.gainAgainst(search.getRating()), search.searchStartedAt(), search.getDeadlineAt());
    }
}
