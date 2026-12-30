package com.joutio.screen.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.service.GameService;
import com.joutio.game.valueobject.GameHistoryFilter;
import com.joutio.game.valueobject.GameWord;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.*;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.SearchText;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/** Toutes les parties du joueur. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class HistoryScreenService {

    private static final Sort NEWEST = Sort.by(Sort.Direction.DESC, "createdAt");

    private final GameService games;
    private final PlayerService players;
    private final PlayerCardService cards;
    private final MatchService matches;

    public HistoryScreen of(PlayerIdentifier me, String text, GameHistoryFilter asked, HistorySort sort, int page, int size) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        GameHistoryFilter filter = asked.naming(words(me, text));
        Page<Game> found = switch (sort) {
            case RECENT -> games.history(me, filter, PageRequest.of(page, size, NEWEST));
            case OLDEST -> games.history(me, filter, PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt")));
            case SCORE -> games.bestScores(me, filter, PageRequest.of(page, size));
        };
        List<MatchItem> lines = matches.of(me, found.getContent(), language);
        SearchResponse<Game> shape = SearchResponse.of(found, Function.identity());
        // Le tri par score dépend de la place du joueur : la page ne le porte pas.
        List<SearchResponse.SortResponse> sorts = sort == HistorySort.SCORE
                ? List.of(new SearchResponse.SortResponse("score", Sort.Direction.DESC))
                : shape.sorts();
        return new HistoryScreen(
                new SearchResponse<>(lines, shape.pageNumber(), shape.pageSize(), shape.totalElements(), shape.totalPages(), sorts,
                        shape.first(), shape.last(), shape.empty()),
                filter.opponent() == null ? null : cards.of(List.of(filter.opponent())).get(filter.opponent()),
                filter.topic() == null ? null : playedTopic(me, filter.topic(), language));
    }

    private List<GameWord> words(PlayerIdentifier me, String text) {
        List<String> words = SearchText.words(text).toList();
        if (words.isEmpty()) {
            return List.of();
        }
        Set<PlayerIdentifier> opponents = games.opponents(me);
        return words.stream().map(word -> new GameWord(word, players.named(word, opponents))).toList();
    }

    /** Le sujet tel qu'il a été joué la dernière fois, même supprimé depuis ; rien s'il ne l'a jamais joué. */
    private @Nullable TopicItem playedTopic(PlayerIdentifier me, TopicIdentifier topic, Language language) {
        return games.history(me, new GameHistoryFilter(topic, null, null, null), PageRequest.of(0, 1, NEWEST)).stream()
                .findFirst()
                .map(game -> TopicItem.of(game.playedTopic(), language))
                .orElse(null);
    }
}
