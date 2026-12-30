package com.joutio.progression.service;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.TopicProgress;
import com.joutio.progression.repository.TopicProgresses;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.List;
import java.util.Optional;
import com.joutio.progression.valueobject.UnlockedTitle;
import com.joutio.topic.valueobject.TitleTier;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TopicProgressService {

    private final TopicProgresses topics;

    public Page<TopicProgress> played(PlayerIdentifier player, Pageable page) {
        return topics.findByPlayer(Association.forId(player), page);
    }

    /** Les paliers atteints, tous sujets confondus ; sans {@code tier}, tous les paliers. */
    public Page<UnlockedTitle> titles(PlayerIdentifier player, @Nullable TitleTier tier, Sort.Direction byDate, int page, int size) {
        return titles(player, tier, PageRequest.of(page, size, ordered(byDate)));
    }

    /** Les mêmes, sans pagination : pour les chercher par leur nom, que seul leur sujet connaît. */
    public List<UnlockedTitle> titles(PlayerIdentifier player, @Nullable TitleTier tier, Sort.Direction byDate) {
        return titles(player, tier, Pageable.unpaged(ordered(byDate))).getContent();
    }

    private Page<UnlockedTitle> titles(PlayerIdentifier player, @Nullable TitleTier tier, Pageable asked) {
        return tier == null ? topics.findTitles(Association.forId(player), asked)
                : topics.findTitlesOfTier(Association.forId(player), tier, asked);
    }

    /** La date est la valeur d'une table : JPQL la nomme {@code value(t)}, que seul un tri « unsafe » laisse telle quelle. */
    private static Sort ordered(Sort.Direction byDate) {
        return JpaSort.unsafe(byDate, "value(t)").andUnsafe(Sort.Direction.ASC, "p.topic", "key(t)");
    }

    public Optional<TopicProgress> of(PlayerIdentifier player, TopicIdentifier topic) {
        return topics.findByPlayerAndTopic(Association.forId(player), Association.forId(topic));
    }
}
