package com.joutio.game.repository;

import com.joutio.game.aggregate.Game;
import com.joutio.game.aggregate.GameResult;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.identifier.GameResultIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Query;

public interface GameResults extends Repository<GameResult, GameResultIdentifier> {

    GameResult save(GameResult result);

    Optional<GameResult> findByGame(Association<Game, GameIdentifier> game);

    /** Les résultats que ce joueur regarde. */
    @Query("select r from GameResult r where (r.first = :player and r.firstPresent = true) or (r.second = :player and r.secondPresent = true)")
    List<GameResult> findByPresent(Association<Player, PlayerIdentifier> player);
}
