package com.joutio.screen.service;

import com.joutio.collection.aggregate.Loadout;
import com.joutio.collection.service.LoadoutService;
import com.joutio.collection.valueobject.WornTitle;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.service.TopicMasteryService;
import com.joutio.progression.valueobject.UnlockedTitle;
import com.joutio.screen.view.*;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.valueobject.SearchText;
import com.joutio.topic.valueobject.TitleTier;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

/** Tous les titres du joueur, ou ceux dont le titre et le sujet, tels qu'il les lit, portent chaque mot de sa saisie. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TitlesScreenService {

    private final PlayerService players;
    private final LoadoutService loadouts;
    private final TopicMasteryService masteries;
    private final TopicItemService topics;

    public TitlesScreen of(PlayerIdentifier me, String text, @Nullable TitleTier tier, TitleSort sort, int page, int size) {
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        WornTitle worn = loadouts.find(me).flatMap(Loadout::title).orElse(null);
        Sort.Direction direction = sort == TitleSort.RECENT ? Sort.Direction.DESC : Sort.Direction.ASC;
        List<String> words = SearchText.words(text).toList();
        Page<UnlockedTitle> unlocked;
        TopicItemService.NamedTopics named;
        if (words.isEmpty()) {
            unlocked = masteries.titles(me, tier, direction, page, size);
            named = topics.of(unlocked.getContent(), worn, language);
        } else {
            List<UnlockedTitle> all = masteries.titles(me, tier, direction);
            named = topics.of(all, worn, language);
            unlocked = page(all.stream().filter(title -> named.mentions(title, words)).toList(), PageRequest.of(page, size));
        }
        SearchResponse<TitleItem> shape = SearchResponse.of(unlocked, named::title);
        return new TitlesScreen(
                named.equipped(worn),
                new SearchResponse<>(shape.content(), shape.pageNumber(), shape.pageSize(), shape.totalElements(), shape.totalPages(),
                        List.of(new SearchResponse.SortResponse("unlockedAt", direction)), shape.first(), shape.last(), shape.empty()));
    }

    private static Page<UnlockedTitle> page(List<UnlockedTitle> found, PageRequest asked) {
        return new PageImpl<>(found.stream().skip(asked.getOffset()).limit(asked.getPageSize()).toList(), asked, found.size());
    }
}
