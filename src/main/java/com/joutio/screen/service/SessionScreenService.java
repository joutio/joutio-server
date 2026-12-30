package com.joutio.screen.service;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.PremiumItem;
import com.joutio.screen.view.SessionScreen;
import com.joutio.shared.valueobject.Language;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** L'entrée dans l'application. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SessionScreenService {

    private final PlayerService players;
    private final AccountService accounts;
    private final PlayerCardService cards;
    private final Clock clock;

    public SessionScreen session(PlayerIdentifier me) {
        Optional<Account> account = accounts.find(new AccountIdentifier(me.id()));
        return new SessionScreen(
                cards.of(List.of(me)).get(me),
                players.find(me).map(Player::getLanguage).orElse(Language.FR),
                account.flatMap(it -> it.premium(clock.instant()))
                        .map(premium -> new PremiumItem(premium.getUntil()))
                        .orElse(null),
                account.map(Account::isStaff).orElse(false));
    }
}
