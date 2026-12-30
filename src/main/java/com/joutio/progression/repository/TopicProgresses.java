package com.joutio.progression.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.aggregate.TopicProgress;
import com.joutio.progression.identifier.TopicProgressIdentifier;
import com.joutio.progression.valueobject.LeaderboardRow;
import com.joutio.progression.valueobject.TopicTally;
import com.joutio.progression.valueobject.UnlockedTitle;
import com.joutio.topic.valueobject.TitleTier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface TopicProgresses extends Repository<TopicProgress, TopicProgressIdentifier> {

    TopicProgress save(TopicProgress progress);

    Page<TopicProgress> findByPlayer(Association<Player, PlayerIdentifier> player, Pageable page);

    @Query(value = "select p.topic as topic, key(t) as tier, value(t) as unlockedAt from TopicProgress p join p.titles t where p.player = :player",
            countQuery = "select count(value(t)) from TopicProgress p join p.titles t where p.player = :player")
    Page<UnlockedTitle> findTitles(Association<Player, PlayerIdentifier> player, Pageable page);

    @Query(value = "select p.topic as topic, key(t) as tier, value(t) as unlockedAt from TopicProgress p join p.titles t where p.player = :player and key(t) = :tier",
            countQuery = "select count(value(t)) from TopicProgress p join p.titles t where p.player = :player and key(t) = :tier")
    Page<UnlockedTitle> findTitlesOfTier(Association<Player, PlayerIdentifier> player, TitleTier tier, Pageable page);

    /** La version avance même quand seul un mois change. */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<TopicProgress> findForChangeByPlayerAndTopic(Association<Player, PlayerIdentifier> player, Association<Topic, TopicIdentifier> topic);

    Optional<TopicProgress> findByPlayerAndTopic(Association<Player, PlayerIdentifier> player, Association<Topic, TopicIdentifier> topic);

    @Query("select new com.joutio.progression.valueobject.TopicTally(coalesce(max(p.xp), 0), cast(count(p) as integer)) from TopicProgress p where p.player = :player and p.xp > 0")
    TopicTally tally(Association<Player, PlayerIdentifier> player);

    @Query("select p.player as player, p.xp as xp from TopicProgress p where p.topic = :topic and p.xp > 0 order by p.xp desc, p.player")
    Page<LeaderboardRow> findAllTime(Association<Topic, TopicIdentifier> topic, Pageable page);

    @Query("select p.player as player, p.xp as xp from TopicProgress p where p.topic = :topic and p.xp > 0 and p.player in :players order by p.xp desc, p.player")
    Page<LeaderboardRow> findAllTimeAmong(Association<Topic, TopicIdentifier> topic, Collection<Association<Player, PlayerIdentifier>> players, Pageable page);

    @Query("""
            select m.player as player, m.xp as xp from TopicMonth m
            where m.topic = :topic and m.month = :month and m.xp > 0 order by m.xp desc, m.player""")
    Page<LeaderboardRow> findMonth(Association<Topic, TopicIdentifier> topic, LocalDate month, Pageable page);

    @Query("""
            select m.player as player, m.xp as xp from TopicMonth m
            where m.topic = :topic and m.month = :month and m.xp > 0 and m.player in :players order by m.xp desc, m.player""")
    Page<LeaderboardRow> findMonthAmong(Association<Topic, TopicIdentifier> topic, LocalDate month,
                                        Collection<Association<Player, PlayerIdentifier>> players, Pageable page);

    @Query("select count(p) from TopicProgress p where p.topic = :topic and (p.xp > :xp or p.xp = :xp and p.player < :player)")
    long countBefore(Association<Topic, TopicIdentifier> topic, int xp, Association<Player, PlayerIdentifier> player);

    @Query("select count(p) from TopicProgress p where p.topic = :topic and p.player in :players and (p.xp > :xp or p.xp = :xp and p.player < :player)")
    long countBeforeAmong(Association<Topic, TopicIdentifier> topic, int xp, Association<Player, PlayerIdentifier> player,
                          Collection<Association<Player, PlayerIdentifier>> players);

    @Query("""
            select count(m) from TopicMonth m
            where m.topic = :topic and m.month = :month and (m.xp > :xp or m.xp = :xp and m.player < :player)""")
    long countMonthBefore(Association<Topic, TopicIdentifier> topic, LocalDate month, int xp, Association<Player, PlayerIdentifier> player);

    @Query("""
            select count(m) from TopicMonth m
            where m.topic = :topic and m.month = :month and m.player in :players and (m.xp > :xp or m.xp = :xp and m.player < :player)""")
    long countMonthBeforeAmong(Association<Topic, TopicIdentifier> topic, LocalDate month, int xp, Association<Player, PlayerIdentifier> player,
                               Collection<Association<Player, PlayerIdentifier>> players);

    void deleteByPlayer(Association<Player, PlayerIdentifier> player);
}
