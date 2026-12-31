package com.joutio.progression.repository;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.DuelGains;
import com.joutio.progression.identifier.DuelGainsIdentifier;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Query;
import com.joutio.progression.valueobject.PlayedDay;

public interface AllDuelGains extends Repository<DuelGains, DuelGainsIdentifier> {

    DuelGains save(DuelGains gains);

    List<DuelGains> findByGame(Association<Game, GameIdentifier> game);

    boolean existsByGame(Association<Game, GameIdentifier> game);

    Optional<DuelGains> findByPlayerAndGame(Association<Player, PlayerIdentifier> player, Association<Game, GameIdentifier> game);

    List<DuelGains> findByPlayerAndGameIn(Association<Player, PlayerIdentifier> player, Collection<Association<Game, GameIdentifier>> games);

    int countByPlayerAndOpponentAndDayAndRatedTrue(Association<Player, PlayerIdentifier> player, Association<Player, PlayerIdentifier> opponent, LocalDate day);

    @Query("select g.day as day, count(g) as games from DuelGains g where g.player = :player and g.day between :from and :to group by g.day order by g.day")
    List<PlayedDay> findDays(Association<Player, PlayerIdentifier> player, LocalDate from, LocalDate to);

    @Query("select cast(count(distinct g.day) as integer) from DuelGains g where g.player = :player")
    int countDays(Association<Player, PlayerIdentifier> player);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
