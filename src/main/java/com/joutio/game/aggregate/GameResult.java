package com.joutio.game.aggregate;

import com.joutio.game.event.GameResultEvent.ResultEntered;
import com.joutio.game.event.GameResultEvent.ResultLeft;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.identifier.GameResultIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.exception.Problem;
import jakarta.persistence.Version;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.http.HttpStatus;

/** Le résultat d'un duel terminé, où ses deux joueurs se retrouvent : qui le regarde encore. Il naît à la première entrée. */
@Getter
public class GameResult extends AbstractAggregateRoot<GameResult> implements AggregateRoot<GameResult, GameResultIdentifier> {

    private final GameResultIdentifier id;
    private final Association<Game, GameIdentifier> game;
    private final Association<Player, PlayerIdentifier> first;
    private final Association<Player, PlayerIdentifier> second;
    private boolean firstPresent;
    private boolean secondPresent;
    private @Version Long version;

    public GameResult(GameIdentifier game, PlayerIdentifier first, PlayerIdentifier second) {
        this.id = new GameResultIdentifier(UUID.randomUUID());
        this.game = Association.forId(game);
        this.first = Association.forId(first);
        this.second = Association.forId(second);
    }

    /** Déjà là : sans effet. */
    public GameResult enter(PlayerIdentifier player) {
        PlayerIdentifier opponent = opponentOf(player);
        if (!present(player)) {
            show(player, true);
            registerEvent(new ResultEntered(id, game.getId(), player, opponent));
        }
        return this;
    }

    /** Déjà parti : sans effet. */
    public GameResult leave(PlayerIdentifier player) {
        PlayerIdentifier opponent = opponentOf(player);
        if (present(player)) {
            show(player, false);
            registerEvent(new ResultLeft(id, game.getId(), player, opponent));
        }
        return this;
    }

    public boolean present(PlayerIdentifier player) {
        return first.pointsTo(player) ? firstPresent : second.pointsTo(player) && secondPresent;
    }

    public PlayerIdentifier opponentOf(PlayerIdentifier player) {
        if (first.pointsTo(player)) {
            return second.getId();
        }
        if (second.pointsTo(player)) {
            return first.getId();
        }
        throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:game:participantNotInGame", "Ce joueur n'est pas dans cette partie");
    }

    private void show(PlayerIdentifier player, boolean present) {
        if (first.pointsTo(player)) {
            firstPresent = present;
        } else {
            secondPresent = present;
        }
    }
}
