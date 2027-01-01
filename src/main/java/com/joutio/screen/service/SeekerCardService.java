package com.joutio.screen.service;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.PlayerRating;
import com.joutio.progression.aggregate.PlayerStatistics;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.progression.service.PlayerStatisticsService;
import com.joutio.screen.view.DuelPlayerCard;
import com.joutio.screen.view.SeekerCard;
import com.joutio.shared.valueobject.Language;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

/** La carte d'un joueur qui attend un adversaire, et la sienne. Un joueur effacé n'en a pas. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class SeekerCardService {

    private final DuelPlayerService duelPlayers;
    private final PlayerRatingService ratings;
    private final PlayerStatisticsService statistics;

    /** La sienne, telle qu'un joueur de son niveau la voit. */
    Optional<SeekerCard> own(PlayerIdentifier me, Language language) {
        PlayerRating mine = ratings.of(me);
        return Optional.ofNullable(duelPlayers.cards(List.of(me)).get(me)).map(card -> card(me, card, mine.getRating(), mine, language));
    }

    SeekerCard card(PlayerIdentifier player, DuelPlayerCard card, int rating, PlayerRating reader, Language language) {
        PlayerStatistics record = statistics.of(player);
        return new SeekerCard(card, duelPlayers.title(player, language), record.getWins(), record.duels(), reader.gainAgainst(rating));
    }
}
