package com.joutio.screen.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.aggregate.PlayerProgress;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.service.PlayerProgressService;
import com.joutio.progression.valueobject.Avatar;
import com.joutio.progression.valueobject.AvatarStyle;
import com.joutio.progression.valueobject.BadgeRung;
import com.joutio.screen.view.AvatarScreen;
import com.joutio.screen.view.EquippedTitle;
import com.joutio.screen.view.LockerStylesStyleAccess;
import com.joutio.screen.view.MicahRewardItem;
import com.joutio.screen.view.PlayerAvatar;
import com.joutio.screen.view.PlayerLocker;
import java.util.Arrays;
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
    private final PlayerProgressService progress;
    private final AccountService accounts;

    public AvatarScreen of(PlayerIdentifier me) {
        Optional<Locker> locker = lockers.find(me);
        PlayerProgress played = progress.of(me);
        boolean premium = accounts.premium(new AccountIdentifier(me.id()));
        boolean unlocked = played.micahUnlocked();
        Optional<Avatar> avatar = locker.flatMap(Locker::avatar);
        PlayerLocker shown = new PlayerLocker(me,
                avatar.map(PlayerAvatar::of).orElse(null),
                locker.flatMap(Locker::title).map(title -> new EquippedTitle(title.topic(), title.tier().name())).orElse(null),
                unlocked ? Set.of(PlayerAvatar.Style.MICAH) : Set.of(),
                premium,
                Arrays.stream(AvatarStyle.values())
                        .map(style -> new LockerStylesStyleAccess(PlayerAvatar.Style.valueOf(style.name()), style.state(premium, unlocked)))
                        .toList(),
                locker.map(Locker::getVersion).orElse(-1L));
        return new AvatarScreen(shown, micah(me));
    }

    /** La récompense Micah, aussi montrée par la Série. La progression est la série en cours, même une fois le palier gagné. */
    public MicahRewardItem micah(PlayerIdentifier me) {
        PlayerProgress played = progress.of(me);
        boolean worn = lockers.find(me).flatMap(Locker::avatar).map(it -> it.style() == AvatarStyle.MICAH).orElse(false);
        BadgeRung rung = PlayerProgress.MICAH_REWARD;
        return new MicahRewardItem(rung.badge(), rung.badge().type(), rung.tier(), rung.target(),
                Math.min(progress.dayStreak(me), rung.target()), played.getBadges().get(rung), played.micahUnlocked(), worn);
    }
}
