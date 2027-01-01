package com.joutio.matchmaking.repository;

import com.joutio.matchmaking.aggregate.QuickMatch;
import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.matchmaking.valueobject.Availability;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface QuickMatches extends Repository<QuickMatch, QuickMatchIdentifier> {

    QuickMatch save(QuickMatch quickMatch);

    Optional<QuickMatch> findById(QuickMatchIdentifier id);

    Optional<QuickMatch> findByPlayerAndEndedAtIsNull(Association<Player, PlayerIdentifier> player);

    List<QuickMatch> findByTopicAndEndedAtIsNull(Association<Topic, TopicIdentifier> topic);

    List<QuickMatch> findByAnswerBeforeLessThanAndEndedAtIsNull(Instant now);

    /** Celles des autres joueurs, du plus proche en Elo au plus éloigné, puis de la plus ancienne. */
    @Query("""
            select q from QuickMatch q
            where q.endedAt is null and q.availability = :availability and q.player <> :player
            order by abs(q.rating - :rating), q.createdAt
            """)
    List<QuickMatch> findOthers(Association<Player, PlayerIdentifier> player, Availability availability, int rating);

    int countByAvailabilityAndEndedAtIsNull(Availability availability);

    @Modifying
    @Query("delete from QuickMatch q where q.endedAt < :limit")
    void deleteEndedBefore(Instant limit);
}
