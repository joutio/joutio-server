package com.joutio.screen.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.Possession;
import com.joutio.progression.service.PlayerProgressService;
import com.joutio.progression.service.PossessionService;
import com.joutio.progression.valueobject.Article;
import com.joutio.progression.valueobject.AvatarStyle;
import com.joutio.progression.valueobject.AvatarStyleState;
import com.joutio.progression.valueobject.Badge;
import com.joutio.progression.valueobject.BadgeReward;
import com.joutio.progression.valueobject.BadgeRung;
import com.joutio.progression.valueobject.BadgeStanding;
import com.joutio.screen.view.ArticleItem;
import com.joutio.screen.view.CollectionScreen;
import com.joutio.screen.view.PlayerAvatar;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

/** Le Coffre, relu aux signaux {@code LOCKER} et {@code PROGRESSION}. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class CollectionScreenService {

    private final PossessionService possessions;
    private final PlayerProgressService progress;
    private final AccountService accounts;

    public CollectionScreen of(PlayerIdentifier me) {
        return new CollectionScreen(articles(me));
    }

    /** Tout le catalogue, dans son ordre. */
    public List<ArticleItem> articles(PlayerIdentifier me) {
        Map<Article, Possession> owned = possessions.of(me).stream().collect(Collectors.toMap(Possession::getArticle, Function.identity()));
        Map<Badge, BadgeStanding> standings = progress.badges(me).stream().collect(Collectors.toMap(BadgeStanding::badge, Function.identity()));
        boolean premium = accounts.premium(new AccountIdentifier(me.id()));
        return Arrays.stream(Article.values()).map(article -> {
            Optional<AvatarStyle> style = AvatarStyle.of(article);
            return new ArticleItem(
                    article,
                    article.getType(),
                    style.map(it -> PlayerAvatar.Style.valueOf(it.name())).orElse(null),
                    acquisitions(owned.get(article)),
                    BadgeReward.giving(article).map(reward -> condition(reward.rung(), standings)).orElse(null),
                    usable(article, style, premium, owned.keySet()));
        }).toList();
    }

    private static boolean usable(Article article, Optional<AvatarStyle> style, boolean premium, Set<Article> owned) {
        return style.map(it -> it.state(premium, owned) == AvatarStyleState.AVAILABLE).orElse(owned.contains(article));
    }

    private static List<ArticleItem.Acquisition> acquisitions(@Nullable Possession possession) {
        if (possession == null) {
            return List.of();
        }
        return possession.getOrigins().entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .map(it -> new ArticleItem.Acquisition(it.getKey(), it.getValue()))
                .toList();
    }

    private static ArticleItem.Condition condition(BadgeRung rung, Map<Badge, BadgeStanding> standings) {
        Badge badge = rung.badge();
        int current = standings.get(badge).current();
        return new ArticleItem.Condition(
                badge,
                badge.type(),
                badge.family(),
                rung.tier(),
                badge.metric(),
                rung.target(),
                Math.min(current, rung.target()));
    }
}
