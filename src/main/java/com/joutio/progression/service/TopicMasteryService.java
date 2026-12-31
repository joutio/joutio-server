package com.joutio.progression.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.TopicMastery;
import com.joutio.progression.repository.TopicMasteries;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.progression.valueobject.TopicTally;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.List;
import java.util.Optional;
import com.joutio.progression.valueobject.UnlockedTitle;
import com.joutio.shared.exception.ConcurrentChange;
import com.joutio.topic.valueobject.TitleTier;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.JpaSort;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class TopicMasteryService {

    private final TopicMasteries masteries;

    @Transactional(readOnly = true)
    public Page<TopicMastery> played(PlayerIdentifier player, Pageable page) {
        return masteries.findByPlayer(Association.forId(player), page);
    }

    /** Les paliers atteints, tous sujets confondus ; sans {@code tier}, tous les paliers. */
    @Transactional(readOnly = true)
    public Page<UnlockedTitle> titles(PlayerIdentifier player, @Nullable TitleTier tier, Sort.Direction byDate, int page, int size) {
        return titles(player, tier, PageRequest.of(page, size, ordered(byDate)));
    }

    /** Les mêmes, sans pagination : pour les chercher par leur nom, que seul leur sujet connaît. */
    @Transactional(readOnly = true)
    public List<UnlockedTitle> titles(PlayerIdentifier player, @Nullable TitleTier tier, Sort.Direction byDate) {
        return titles(player, tier, Pageable.unpaged(ordered(byDate))).getContent();
    }

    private Page<UnlockedTitle> titles(PlayerIdentifier player, @Nullable TitleTier tier, Pageable asked) {
        return tier == null ? masteries.findTitles(Association.forId(player), asked)
                : masteries.findTitlesOfTier(Association.forId(player), tier, asked);
    }

    /** La date est la valeur d'une table : JPQL la nomme {@code value(t)}, que seul un tri « unsafe » laisse telle quelle. */
    private static Sort ordered(Sort.Direction byDate) {
        return JpaSort.unsafe(byDate, "value(t)").andUnsafe(Sort.Direction.ASC, "p.topic", "key(t)");
    }

    @Transactional(readOnly = true)
    public Optional<TopicMastery> of(PlayerIdentifier player, TopicIdentifier topic) {
        return masteries.findByPlayerAndTopic(Association.forId(player), Association.forId(topic));
    }

    /** Le meilleur sujet et le nombre de sujets, pour les badges. */
    TopicTally tally(PlayerIdentifier player) {
        return masteries.tally(Association.forId(player));
    }

    /** Ajoute l'XP d'un duel et rend les paliers qu'il ouvre. */
    Set<TitleTier> played(PlayerIdentifier player, DuelFact duel) {
        TopicMastery mastery = masteries.findForChangeByPlayerAndTopic(Association.forId(player), Association.forId(duel.topic()))
                .orElseGet(() -> new TopicMastery(player, duel.topic()));
        Set<TitleTier> opened = mastery.gain(duel.xp(), duel.endedAt());
        masteries.save(mastery);
        return opened;
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        masteries.deleteByPlayer(Association.forId(new PlayerIdentifier(event.account().id())));
    }
}
