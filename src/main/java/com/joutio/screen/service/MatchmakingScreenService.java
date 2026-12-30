package com.joutio.screen.service;

import com.joutio.matchmaking.aggregate.Matchmaking;
import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.service.MatchmakingService;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.screen.view.DuelPlayerCard;
import com.joutio.screen.view.MatchmakingScreen;
import com.joutio.screen.view.MatchmakingState;
import com.joutio.screen.view.TopicItem;
import com.joutio.shared.exception.Problem;
import com.joutio.shared.valueobject.Language;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

/** L'écran d'une recherche d'adversaire, lisible par son seul joueur. */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MatchmakingScreenService {

    private final MatchmakingService matchmakings;
    private final PlayerService players;
    private final DuelPlayerService duelPlayers;

    public MatchmakingScreen of(PlayerIdentifier me, MatchmakingIdentifier id) {
        Matchmaking search = matchmakings.find(id).filter(it -> it.getPlayer().pointsTo(me))
                .orElseThrow(MatchmakingScreenService::notFound);
        Language language = players.find(me).map(Player::getLanguage).orElse(Language.FR);
        DuelPlayerCard opponent = null;
        if (search.getOpponent() != null) {
            opponent = duelPlayers.cards(List.of(search.getOpponent().getId())).get(search.getOpponent().getId());
        }
        return new MatchmakingScreen(search.getId(), TopicItem.of(search.playedTopic(), language),
                opponent, MatchmakingState.of(search));
    }

    private static Problem notFound() {
        return new Problem(HttpStatus.NOT_FOUND, "urn:joutio:matchmaking:notFound", "Unknown matchmaking");
    }
}
