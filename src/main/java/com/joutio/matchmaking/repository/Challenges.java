package com.joutio.matchmaking.repository;

import com.joutio.matchmaking.aggregate.Challenge;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.valueobject.ChallengeStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface Challenges extends Repository<Challenge, ChallengeIdentifier> {

    Challenge save(Challenge challenge);

    Optional<Challenge> findById(ChallengeIdentifier id);

    @Query("select c from Challenge c where c.status = :status and (c.issuer = :player or c.opponent = :player)")
    List<Challenge> findByStatusAndPlayer(ChallengeStatus status, Association<Player, PlayerIdentifier> player);

    Page<Challenge> findByStatusAndOpponent(ChallengeStatus status, Association<Player, PlayerIdentifier> opponent, Pageable page);

    Optional<Challenge> findFirstByStatusAndOpponentAndRematchOfNotNullAndExpiresAtAfterOrderByCreatedAtDesc(
            ChallengeStatus status, Association<Player, PlayerIdentifier> opponent, Instant now);

    List<Challenge> findTop20ByStatusAndIssuerOrderByCreatedAtDesc(ChallengeStatus status, Association<Player, PlayerIdentifier> issuer);

    List<Challenge> findTop20ByStatusAndIssuerOrderByEndedAtDesc(ChallengeStatus status, Association<Player, PlayerIdentifier> issuer);

    List<Challenge> findTop20ByStatusAndOpponentOrderByEndedAtDesc(ChallengeStatus status, Association<Player, PlayerIdentifier> opponent);

    List<Challenge> findByStatusAndTopic(ChallengeStatus status, Association<Topic, TopicIdentifier> topic);

    List<Challenge> findByStatusAndExpiresAtBefore(ChallengeStatus status, Instant limit);

    @Modifying
    @Query("delete from Challenge c where c.endedAt < :limit")
    void deleteEndedBefore(Instant limit);
}
