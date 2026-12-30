package com.joutio.screen.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.service.PossessionService;
import com.joutio.progression.valueobject.Article;
import com.joutio.progression.valueobject.ArticleType;
import com.joutio.progression.valueobject.Avatar;
import com.joutio.progression.valueobject.AvatarStyle;
import com.joutio.screen.view.ArticleItem;
import com.joutio.screen.view.AvatarScreen;
import com.joutio.screen.view.EquippedTitle;
import com.joutio.screen.view.LockerStylesStyleAccess;
import com.joutio.screen.view.PlayerAvatar;
import com.joutio.screen.view.PlayerLocker;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** L'éditeur d'avatar, relu à l'ouverture et aux signaux {@code LOCKER} et {@code PROGRESSION}. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AvatarScreenService {

    private final LockerService lockers;
    private final PossessionService possessions;
    private final CollectionScreenService collection;
    private final AccountService accounts;

    public AvatarScreen of(PlayerIdentifier me) {
        Optional<Locker> locker = lockers.find(me);
        boolean premium = accounts.premium(new AccountIdentifier(me.id()));
        Set<Article> owned = possessions.articles(me);
        Optional<Avatar> avatar = locker.flatMap(Locker::avatar);
        PlayerLocker shown = new PlayerLocker(me,
                avatar.map(PlayerAvatar::of).orElse(null),
                locker.flatMap(Locker::title).map(title -> new EquippedTitle(title.topic(), title.tier().name())).orElse(null),
                premium,
                Arrays.stream(AvatarStyle.values())
                        .map(style -> new LockerStylesStyleAccess(PlayerAvatar.Style.valueOf(style.name()), style.state(premium, owned)))
                        .toList(),
                locker.map(Locker::getVersion).orElse(-1L));
        List<ArticleItem> styles = collection.articles(me).stream().filter(it -> it.type() == ArticleType.AVATAR_STYLE).toList();
        return new AvatarScreen(shown, styles);
    }
}
