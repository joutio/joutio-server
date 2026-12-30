package com.joutio.progression.service;

import com.joutio.identity.event.AccountEvent.AccountDeleted;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.Possession;
import com.joutio.progression.event.PlayerProgressEvent.BadgeEarned;
import com.joutio.progression.repository.Possessions;
import com.joutio.progression.valueobject.Article;
import com.joutio.progression.valueobject.ArticleOrigin;
import com.joutio.progression.valueobject.BadgeReward;
import com.joutio.shared.exception.ConcurrentChange;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.event.annotation.DomainEventHandler;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class PossessionService {

    private final Possessions possessions;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<Possession> of(PlayerIdentifier player) {
        return possessions.findByPlayer(Association.forId(player));
    }

    @Transactional(readOnly = true)
    public Set<Article> articles(PlayerIdentifier player) {
        return of(player).stream().map(Possession::getArticle).collect(Collectors.toSet());
    }

    /** Le badge et son article s'acquièrent ensemble ou pas du tout. */
    @DomainEventHandler
    void on(BadgeEarned event) {
        BadgeReward.of(event.rung()).forEach(reward -> acquire(event.player(), reward.article(), ArticleOrigin.BADGE));
    }

    @ApplicationModuleListener
    void on(AccountDeleted event) {
        possessions.deleteByPlayer(Association.forId(new PlayerIdentifier(event.account().id())));
    }

    private void acquire(PlayerIdentifier player, Article article, ArticleOrigin origin) {
        Instant now = clock.instant();
        possessions.save(possessions.findByPlayerAndArticle(Association.forId(player), article)
                .map(possession -> possession.alsoFrom(origin, now))
                .orElseGet(() -> new Possession(player, article, origin, now)));
    }
}
