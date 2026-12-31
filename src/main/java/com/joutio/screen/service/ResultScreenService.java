package com.joutio.screen.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.problem.GameProblem.GameNotFound;
import com.joutio.game.service.GameResultService;
import com.joutio.game.service.GameService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.DuelGains;
import com.joutio.progression.service.DuelGainsService;
import com.joutio.progression.service.PlayerRatingService;
import com.joutio.progression.service.PlayerStatisticsService;
import com.joutio.progression.service.TopicMasteryService;
import com.joutio.screen.view.ResultScreen;
import com.joutio.shared.valueobject.Language;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

/** L'écran de fin d'un duel, pour ses seuls joueurs ; relu quand le duel est compté. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ResultScreenService {

    private final GameService games;
    private final GameResultService results;
    private final PlayerService players;
    private final DuelGainsService gains;
    private final PlayerRatingService ratings;
    private final PlayerStatisticsService statistics;
    private final TopicMasteryService masteries;
    private final DuelPlayerService duelPlayers;
    private final ChatItemService chats;

    public ResultScreen of(PlayerIdentifier me, GameIdentifier id) {
        Game game = games.find(id).filter(it -> it.players().contains(me))
                .orElseThrow(GameNotFound::new);
        PlayerIdentifier opponent = game.players().stream().filter(it -> !it.equals(me)).findFirst().orElseThrow();
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        return ResultScreen.of(game, me, results.present(id, opponent), duelPlayers.cards(game.players()), language, counted(me, opponent, game), chats.of(game, me));
    }

    /** Rien avant le comptage, ni jamais pour un entraînement. */
    private ResultScreen.@Nullable Counted counted(PlayerIdentifier me, PlayerIdentifier opponent, Game game) {
        Map<PlayerIdentifier, DuelGains> earned = gains.of(game.getId()).stream()
                .collect(Collectors.toMap(it -> it.getPlayer().getId(), Function.identity()));
        if (!earned.containsKey(me)) {
            return null;
        }
        return new ResultScreen.Counted(earned.get(me), earned.get(opponent), ratings.of(me),
                masteries.of(me, game.getTopic().getId()).orElseThrow(),
                new ResultScreen.Streaks(statistics.dayStreak(me), statistics.dayStreak(opponent)));
    }
}
