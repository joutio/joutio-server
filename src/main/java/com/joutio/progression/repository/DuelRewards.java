package com.joutio.progression.repository;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.DuelReward;
import com.joutio.progression.identifier.DuelRewardIdentifier;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Query;
import com.joutio.progression.valueobject.PlayedDay;

public interface DuelRewards extends Repository<DuelReward, DuelRewardIdentifier> {

    DuelReward save(DuelReward reward);

    List<DuelReward> findByGame(Association<Game, GameIdentifier> game);

    boolean existsByGame(Association<Game, GameIdentifier> game);

    Optional<DuelReward> findByPlayerAndGame(Association<Player, PlayerIdentifier> player, Association<Game, GameIdentifier> game);

    List<DuelReward> findByPlayerAndGameIn(Association<Player, PlayerIdentifier> player, Collection<Association<Game, GameIdentifier>> games);

    int countByPlayerAndOpponentAndDayAndRatedTrue(Association<Player, PlayerIdentifier> player, Association<Player, PlayerIdentifier> opponent, LocalDate day);

    @Query("select r.day as day, count(r) as games from DuelReward r where r.player = :player and r.day between :from and :to group by r.day order by r.day")
    List<PlayedDay> findDays(Association<Player, PlayerIdentifier> player, LocalDate from, LocalDate to);

    @Query("select cast(count(distinct r.day) as integer) from DuelReward r where r.player = :player")
    int countDays(Association<Player, PlayerIdentifier> player);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
