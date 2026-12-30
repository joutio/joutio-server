package com.joutio.screen.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameResultService;
import com.joutio.game.service.GameService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.progression.aggregate.DuelReward;
import com.joutio.progression.service.PlayerProgressService;
import com.joutio.progression.service.TopicProgressService;
import com.joutio.screen.view.ResultScreen;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

/** L'écran de fin d'un duel, pour ses seuls joueurs ; relu quand le duel est compté. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ResultScreenService {

    private final GameService games;
    private final GameResultService results;
    private final PlayerService players;
    private final PlayerProgressService progress;
    private final TopicProgressService topicProgress;
    private final DuelPlayerService duelPlayers;

    public ResultScreen of(PlayerIdentifier me, GameIdentifier id) {
        Game game = games.find(id).filter(it -> it.players().contains(me))
                .orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "urn:joutio:game:notFound", "Unknown game"));
        PlayerIdentifier opponent = game.players().stream().filter(it -> !it.equals(me)).findFirst().orElseThrow();
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        return ResultScreen.of(game, me, results.present(id, opponent), duelPlayers.cards(game.players()), language, counted(me, opponent, game));
    }

    /** Rien avant le comptage, ni jamais pour un entraînement. */
    private ResultScreen.@Nullable Counted counted(PlayerIdentifier me, PlayerIdentifier opponent, Game game) {
        Map<PlayerIdentifier, DuelReward> rewards = progress.rewards(game.getId()).stream()
                .collect(Collectors.toMap(it -> it.getPlayer().getId(), Function.identity()));
        if (!rewards.containsKey(me)) {
            return null;
        }
        return new ResultScreen.Counted(rewards.get(me), rewards.get(opponent), progress.of(me),
                topicProgress.of(me, game.getTopic().getId()).orElseThrow(),
                new ResultScreen.Streaks(progress.dayStreak(me), progress.dayStreak(opponent)));
    }
}
