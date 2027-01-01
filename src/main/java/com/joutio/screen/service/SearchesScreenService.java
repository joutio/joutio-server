package com.joutio.screen.service;

import com.joutio.matchmaking.aggregate.Matchmaking;
import com.joutio.matchmaking.aggregate.QuickMatch;
import com.joutio.matchmaking.service.MatchmakingService;
import com.joutio.matchmaking.service.QuickMatchService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.PlayerRating;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.screen.view.DuelPlayerCard;
import com.joutio.screen.view.SearchesScreen;
import com.joutio.screen.view.SearchesScreen.QuickMatchItem;
import com.joutio.screen.view.SearchesScreen.SearchItem;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Qui cherche un adversaire ou a ouvert une partie rapide en ce moment, quel que soit le sujet. Un joueur effacé n'a pas de carte. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SearchesScreenService {

    private static final int PLAYERS = 20;

    private final MatchmakingService matchmakings;
    private final QuickMatchService quickMatches;
    private final PlayerService players;
    private final PlayerRatingService ratings;
    private final DuelPlayerService duelPlayers;
    private final SeekerCardService seekers;
    private final TopicItemService topics;

    public SearchesScreen searches(PlayerIdentifier me) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        PlayerRating mine = ratings.of(me);
        List<Matchmaking> searches = matchmakings.open(me, PLAYERS);
        List<QuickMatch> joinable = quickMatches.joinable(me, PLAYERS);
        Map<PlayerIdentifier, DuelPlayerCard> cards = duelPlayers.cards(Stream.concat(
                searches.stream().map(it -> it.getPlayer().getId()),
                joinable.stream().map(it -> it.getPlayer().getId())).distinct().toList());
        Map<TopicIdentifier, TopicItem> chosen = topics.byId(
                joinable.stream().filter(it -> it.getTopic() != null).map(it -> it.getTopic().getId()).distinct().toList(), language);
        return new SearchesScreen(
                searches.stream()
                        .filter(it -> cards.containsKey(it.getPlayer().getId()))
                        .map(it -> new SearchItem(it.getId(), seekers.card(it.getPlayer().getId(), cards.get(it.getPlayer().getId()), it.getRating(), mine, language),
                                it.playedTopic() == null ? null : TopicItem.of(it.playedTopic(), language), it.searchStartedAt(), it.getDeadlineAt()))
                        .toList(),
                joinable.stream()
                        .filter(it -> cards.containsKey(it.getPlayer().getId()))
                        .map(it -> new QuickMatchItem(it.getId(), seekers.card(it.getPlayer().getId(), cards.get(it.getPlayer().getId()), it.getRating(), mine, language),
                                it.getTopic() == null ? null : chosen.get(it.getTopic().getId())))
                        .toList());
    }
}
