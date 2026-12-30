package com.joutio.screen.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.DuelReward;
import com.joutio.progression.service.PlayerProgressService;
import com.joutio.screen.view.MatchItem;
import com.joutio.screen.view.PlayerCard;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.valueobject.Language;
import java.util.List;
import java.util.Map;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;

/** Les lignes d'un historique vu d'un joueur : sujets, adversaires et gains, chacun lu en une fois. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MatchService {

    private final PlayerCardService cards;
    private final PlayerProgressService progress;

    public List<MatchItem> of(PlayerIdentifier me, List<Game> games, Language language) {
        Map<PlayerIdentifier, PlayerCard> opponents = cards.of(games.stream()
                .filter(game -> game.getBot() == null)
                .map(game -> opponent(game, me))
                .distinct()
                .toList());
        Map<GameIdentifier, DuelReward> rewards = progress.rewards(me, games.stream().map(Game::getId).toList());
        return games.stream()
                .map(game -> item(game, me, opponents, rewards.get(game.getId()), language))
                .toList();
    }

    private static MatchItem item(Game game, PlayerIdentifier me, Map<PlayerIdentifier, PlayerCard> opponents,
                                  DuelReward reward, Language language) {
        boolean bot = game.getBot() != null;
        Integer xp = reward == null ? null : reward.getXp();
        Integer ratingChange = reward == null || !reward.isRated() ? null : reward.getRatingChange();
        return new MatchItem(
                game.getId(),
                TopicItem.of(game.playedTopic(), language),
                bot ? null : opponents.get(opponent(game, me)),
                bot ? MatchItem.OpponentType.BOT : MatchItem.OpponentType.HUMAN,
                game.getBot(),
                game.outcomeFor(me),
                game.score(game.seatOf(me)),
                game.score(game.seatOf(me).other()),
                xp,
                ratingChange,
                game.getEndedAt() == null ? game.getCreatedAt() : game.getEndedAt());
    }

    private static PlayerIdentifier opponent(Game game, PlayerIdentifier me) {
        return game.players().get(game.seatOf(me).other().ordinal());
    }
}
