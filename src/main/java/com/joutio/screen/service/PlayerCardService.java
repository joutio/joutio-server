package com.joutio.screen.service;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.Locker;
import com.joutio.progression.service.LockerService;
import com.joutio.screen.view.PlayerAvatar;
import com.joutio.screen.view.PlayerCard;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

/** Les cartes de plusieurs joueurs, en lectures par lot. Un joueur sans profil n'en a pas. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PlayerCardService {

    private final PlayerService players;
    private final AccountService accounts;
    private final LockerService lockers;
    private final Clock clock;

    public Map<PlayerIdentifier, PlayerCard> of(Collection<PlayerIdentifier> ids) {
        Map<PlayerIdentifier, Player> found = players.byId(ids);
        Map<AccountIdentifier, Account> owners = accounts.byId(ids.stream().map(id -> new AccountIdentifier(id.id())).toList());
        Map<PlayerIdentifier, Locker> worn = lockers.byPlayer(ids);
        Instant now = clock.instant();
        return found.values().stream().collect(Collectors.toMap(Player::getId,
                player -> card(player, owners.get(new AccountIdentifier(player.getId().id())), worn.get(player.getId()), now)));
    }

    private static PlayerCard card(Player player, Account account, Locker locker, Instant now) {
        PlayerAvatar avatar = locker == null ? null : locker.avatar().map(PlayerAvatar::of).orElse(null);
        return new PlayerCard(player.getId(), player.getPseudonym().pseudonym(), avatar,
                account != null && account.premium(now).isPresent(),
                account != null && account.suspension(now).isPresent());
    }
}
