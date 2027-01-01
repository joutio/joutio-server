package com.joutio.screen.service;

import com.joutio.collection.aggregate.Loadout;
import com.joutio.collection.service.LoadoutService;
import com.joutio.collection.valueobject.WornTitle;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.screen.view.DuelPlayerCard;
import com.joutio.screen.view.EquippedTitleItem;
import com.joutio.screen.view.PlayerAvatar;
import com.joutio.screen.view.PlayerCard;
import com.joutio.shared.valueobject.Language;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

/** Les cartes des joueurs d'un duel. Un joueur effacé n'en a pas. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DuelPlayerService {

    private final PlayerService players;
    private final AccountService accounts;
    private final PlayerRatingService ratings;
    private final LoadoutService loadouts;
    private final TopicItemService topics;

    public Map<PlayerIdentifier, DuelPlayerCard> cards(Collection<PlayerIdentifier> seated) {
        return seated.stream()
                .map(players::find)
                .flatMap(Optional::stream)
                .collect(Collectors.toMap(Player::getId, Function.<Player>identity().andThen(this::card)));
    }

    /** Le titre porté, dans la langue du lecteur ; son sujet manque s'il n'existe plus. */
    public @Nullable EquippedTitleItem title(PlayerIdentifier player, Language language) {
        WornTitle worn = loadouts.find(player).flatMap(Loadout::title).orElse(null);
        return topics.of(List.of(), worn, language).equipped(worn);
    }

    private DuelPlayerCard card(Player player) {
        AccountIdentifier account = new AccountIdentifier(player.getId().id());
        boolean bot = account.equals(AccountIdentifier.SYSTEM);
        PlayerAvatar avatar = loadouts.find(player.getId()).flatMap(Loadout::avatar).map(PlayerAvatar::of).orElse(null);
        PlayerCard card = new PlayerCard(player.getId(), player.getPseudonym().pseudonym(), avatar, accounts.premium(account),
                accounts.suspension(account).isPresent());
        return new DuelPlayerCard(card,
                bot ? null : ratings.of(player.getId()).getRating(),
                bot || player.getCountry() == null ? null : player.getCountry().country());
    }
}
