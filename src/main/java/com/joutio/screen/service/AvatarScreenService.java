package com.joutio.screen.service;

import com.joutio.collection.aggregate.Loadout;
import com.joutio.collection.service.LoadoutService;
import com.joutio.collection.service.OwnedCosmeticService;
import com.joutio.collection.valueobject.Avatar;
import com.joutio.collection.valueobject.AvatarStyle;
import com.joutio.collection.valueobject.Cosmetic;
import com.joutio.collection.valueobject.CosmeticType;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.view.AvatarScreen;
import com.joutio.screen.view.AvatarStyleAccess;
import com.joutio.screen.view.CosmeticItem;
import com.joutio.screen.view.EquippedTitle;
import com.joutio.screen.view.PlayerAvatar;
import com.joutio.screen.view.PlayerLoadout;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** L'éditeur d'avatar, relu à l'ouverture et aux signaux {@code COLLECTION} et {@code PROGRESSION}. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AvatarScreenService {

    private final LoadoutService loadouts;
    private final OwnedCosmeticService ownedCosmetics;
    private final CollectionScreenService collection;
    private final AccountService accounts;

    public AvatarScreen of(PlayerIdentifier me) {
        Optional<Loadout> loadout = loadouts.find(me);
        boolean premium = accounts.premium(new AccountIdentifier(me.id()));
        Set<Cosmetic> owned = ownedCosmetics.cosmetics(me);
        Optional<Avatar> avatar = loadout.flatMap(Loadout::avatar);
        PlayerLoadout shown = new PlayerLoadout(me,
                avatar.map(PlayerAvatar::of).orElse(null),
                loadout.flatMap(Loadout::title).map(title -> new EquippedTitle(title.topic(), title.tier().name())).orElse(null),
                premium,
                Arrays.stream(AvatarStyle.values())
                        .map(style -> new AvatarStyleAccess(PlayerAvatar.Style.valueOf(style.name()), style.state(premium, owned)))
                        .toList(),
                loadout.map(Loadout::getVersion).orElse(-1L));
        List<CosmeticItem> cosmetics = collection.cosmetics(me, it -> it.getType() == CosmeticType.AVATAR_STYLE || it.getType() == CosmeticType.AVATAR_TRAIT);
        return new AvatarScreen(shown, cosmetics);
    }
}
