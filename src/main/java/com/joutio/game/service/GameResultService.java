package com.joutio.game.service;

import com.joutio.game.aggregate.Game;
import com.joutio.game.aggregate.GameResult;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.repository.GameResults;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.event.VisitEvent.PlayerWentOffline;
import com.joutio.presence.service.VisitService;
import com.joutio.shared.exception.ConcurrentChange;
import com.joutio.shared.exception.Problem;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.jmolecules.ddd.types.Association;
import org.springframework.http.HttpStatus;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@Retryable(predicate = ConcurrentChange.class, delay = 20, jitter = 10)
@RequiredArgsConstructor
public class GameResultService {

    private final GameResults results;
    private final GameService games;
    private final VisitService visits;

    /**
     * Sans effet sur une partie qui n'est pas terminée ou jouée contre le bot. Un adversaire hors ligne qu'on n'aurait pas vu
     * partir quitte le résultat au même moment.
     */
    public void enter(GameIdentifier id, PlayerIdentifier player) {
        Game game = games.find(id).orElseThrow(() ->
                new Problem(HttpStatus.NOT_FOUND, "urn:joutio:game:notFound", "Cette partie n'existe pas"));
        if (game.getStatus() != GameStatus.FINISHED || game.getBot() != null) {
            return;
        }
        GameResult result = results.findByGame(Association.forId(id))
                .orElseGet(() -> new GameResult(id, game.getFirst().getId(), game.getSecond().getId()))
                .enter(player);
        PlayerIdentifier opponent = result.opponentOf(player);
        if (!visits.online(opponent)) {
            result.leave(opponent);
        }
        results.save(result);
    }

    public void leave(GameIdentifier id, PlayerIdentifier player) {
        results.findByGame(Association.forId(id)).ifPresent(result -> results.save(result.leave(player)));
    }

    @Transactional(readOnly = true)
    public boolean present(GameIdentifier id, PlayerIdentifier player) {
        return results.findByGame(Association.forId(id)).filter(result -> result.present(player)).isPresent();
    }

    /** Revenu entre-temps, le joueur reste. */
    @ApplicationModuleListener
    void on(PlayerWentOffline event) {
        if (!visits.online(event.player())) {
            results.findByPresent(Association.forId(event.player())).forEach(result -> results.save(result.leave(event.player())));
        }
    }
}
