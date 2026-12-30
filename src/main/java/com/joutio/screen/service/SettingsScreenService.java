package com.joutio.screen.service;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.notification.service.NotificationPreferencesService;
import com.joutio.player.aggregate.Block;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.BlockService;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.BlockedPlayersScreen;
import com.joutio.screen.view.PlayerRowItem;
import com.joutio.screen.view.PremiumItem;
import com.joutio.screen.view.SettingsScreen;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import com.joutio.shared.valueobject.SearchResponse;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.boot.info.BuildProperties;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

/** Les Réglages, et la page des joueurs bloqués. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SettingsScreenService {

    private final AccountService accounts;
    private final PlayerService players;
    private final NotificationPreferencesService preferences;
    private final BlockService blocks;
    private final PlayerRowService rows;
    private final BuildProperties build;
    private final Clock clock;

    public SettingsScreen settings(PlayerIdentifier me) {
        Account account = accounts.find(new AccountIdentifier(me.id()))
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:user:notFound", "The user " + me.id() + " was not found"));
        Optional<Player> player = players.find(me);
        return new SettingsScreen(
                account.getEmail().email(),
                Set.copyOf(account.getProviders()),
                account.getBirthDate(),
                account.premium(clock.instant()).map(premium -> new PremiumItem(premium.getUntil())).orElse(null),
                player.map(Player::getLanguage).orElse(Language.FR),
                player.map(Player::isAutoTrainOnTimeout).orElse(true),
                preferences.disabled(me),
                build.getVersion());
    }

    public BlockedPlayersScreen blocked(PlayerIdentifier me, int page, int size) {
        Page<Block> blocked = blocks.blockedBy(me, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "since")));
        List<PlayerRowItem> lines = rows.of(blocked.stream().map(block -> block.getBlocked().getId()).toList());
        SearchResponse<Block> shape = SearchResponse.of(blocked, Function.identity());
        return new BlockedPlayersScreen(new SearchResponse<>(lines, shape.pageNumber(), shape.pageSize(), shape.totalElements(),
                shape.totalPages(), shape.sorts(), shape.first(), shape.last(), shape.empty()));
    }
}
