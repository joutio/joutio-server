package com.joutio.matchmaking.repository;

import com.joutio.matchmaking.aggregate.Matchmaking;
import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.matchmaking.valueobject.MatchmakingStatus;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface Matchmakings extends Repository<Matchmaking, MatchmakingIdentifier> {

    Matchmaking save(Matchmaking matchmaking);

    Optional<Matchmaking> findById(MatchmakingIdentifier id);

    List<Matchmaking> findByStatus(MatchmakingStatus status);

    List<Matchmaking> findByStatusAndPlayer(MatchmakingStatus status, Association<Player, PlayerIdentifier> player);

    List<Matchmaking> findByStatusAndCreatedAtBefore(MatchmakingStatus status, Instant limit);

    List<Matchmaking> findByStatusAndTopic(MatchmakingStatus status, Association<Topic, TopicIdentifier> topic);

    /** Les autres joueurs qui cherchent sur ce sujet ou au hasard, du plus proche en Elo au plus éloigné, puis du plus ancien. */
    @Query("""
            select m from Matchmaking m
            where m.status = com.joutio.matchmaking.valueobject.MatchmakingStatus.SEARCHING and m.deadlineAt > :now
              and (m.topic = :topic or m.topic is null) and m.player <> :player and abs(m.rating - :rating) <= :gap
            order by abs(m.rating - :rating), m.createdAt
            """)
    List<Matchmaking> findOpponents(Association<Topic, TopicIdentifier> topic, Association<Player, PlayerIdentifier> player, int rating, int gap, Instant now);

    /** Les autres joueurs qui cherchent, quel que soit le sujet, du plus proche en Elo au plus éloigné, puis du plus ancien. */
    @Query("""
            select m from Matchmaking m
            where m.status = com.joutio.matchmaking.valueobject.MatchmakingStatus.SEARCHING and m.deadlineAt > :now and m.player <> :player
            order by abs(m.rating - :rating), m.createdAt
            """)
    List<Matchmaking> findOthers(Association<Player, PlayerIdentifier> player, int rating, Instant now);

    /** La dernière échéance des recherches en cours ; vide si personne ne cherche. */
    @Query("""
            select max(m.deadlineAt) from Matchmaking m
            where m.status = com.joutio.matchmaking.valueobject.MatchmakingStatus.SEARCHING and m.deadlineAt > :now
            """)
    Optional<Instant> findLastDeadline(Instant now);

    @Modifying
    @Query("delete from Matchmaking m where m.endedAt < :limit")
    void deleteEndedBefore(Instant limit);
}
