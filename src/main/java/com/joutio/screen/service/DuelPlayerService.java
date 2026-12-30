package com.joutio.screen.service;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.service.LockerService;
import com.joutio.progression.service.PlayerProgressService;
import com.joutio.screen.view.DuelPlayerCard;
import com.joutio.screen.view.PlayerAvatar;
import com.joutio.screen.view.PlayerCard;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** Les cartes des joueurs d'un duel. Un joueur effacé n'en a pas. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DuelPlayerService {

    private final PlayerService players;
    private final AccountService accounts;
    private final PlayerProgressService progress;
    private final LockerService lockers;

    public Map<PlayerIdentifier, DuelPlayerCard> cards(Collection<PlayerIdentifier> seated) {
        return seated.stream()
                .map(players::find)
                .flatMap(Optional::stream)
                .collect(Collectors.toMap(Player::getId, Function.<Player>identity().andThen(this::card)));
    }

    private DuelPlayerCard card(Player player) {
        AccountIdentifier account = new AccountIdentifier(player.getId().id());
        boolean bot = account.equals(AccountIdentifier.SYSTEM);
        PlayerAvatar avatar = lockers.find(player.getId()).flatMap(Locker::avatar).map(PlayerAvatar::of).orElse(null);
        PlayerCard card = new PlayerCard(player.getId(), player.getPseudonym().pseudonym(), avatar, accounts.premium(account),
                accounts.suspension(account).isPresent());
        return new DuelPlayerCard(card,
                bot ? null : progress.of(player.getId()).getRating(),
                bot || player.getCountry() == null ? null : player.getCountry().country());
    }
}
