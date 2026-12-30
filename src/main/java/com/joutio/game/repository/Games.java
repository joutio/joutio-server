package com.joutio.game.repository;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.GameStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.persistence.LockModeType;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.jmolecules.ddd.integration.AssociationResolver;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface Games extends Repository<Game, GameIdentifier>, AssociationResolver<Game, GameIdentifier>, JpaSpecificationExecutor<Game> {

    Game save(Game game);

    int countByStatus(GameStatus status);

    /** La version avance même quand seule une manche change : deux réponses simultanées ne s'écrasent pas. */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<Game> findForChangeById(GameIdentifier id);

    List<Game> findByNextStepAtBefore(Instant limit);

    @Query("select g from Game g where g.status = :status and (g.first = :player or g.second = :player) order by g.createdAt desc")
    List<Game> findByStatusAndPlayer(GameStatus status, Association<Player, PlayerIdentifier> player);

    @Query("select g from Game g where g.status = :status and (g.first in :players or g.second in :players)")
    List<Game> findByStatusAndPlayers(GameStatus status, Collection<Association<Player, PlayerIdentifier>> players);

    /** Ses adversaires quand il tenait la première place, hors entraînement. */
    @Query("select distinct g.second from Game g where g.first = :player and g.bot is null")
    List<Association<Player, PlayerIdentifier>> findSecondsAgainst(Association<Player, PlayerIdentifier> player);

    /** Ses adversaires quand il tenait la seconde. */
    @Query("select distinct g.first from Game g where g.second = :player and g.bot is null")
    List<Association<Player, PlayerIdentifier>> findFirstsAgainst(Association<Player, PlayerIdentifier> player);

    @Query("select g from Game g where g.status = com.joutio.game.valueobject.GameStatus.FINISHED and ((g.first = :one and g.second = :other) or (g.first = :other and g.second = :one))")
    List<Game> findFinishedBetween(Association<Player, PlayerIdentifier> one, Association<Player, PlayerIdentifier> other);

    /** Les questions affichées à au moins un de ces joueurs. */
    @Query("select distinct r.question from Game g join g.rounds r where g.topic = :topic and r.status not in (com.joutio.game.valueobject.RoundStatus.CREATED, com.joutio.game.valueobject.RoundStatus.ANNOUNCED) and (g.first in :players or g.second in :players)")
    List<Association<Question, QuestionIdentifier>> findShownQuestions(Association<Topic, TopicIdentifier> topic, Collection<Association<Player, PlayerIdentifier>> players);

    @Query("""
            select count(distinct r.question) from Game g join g.rounds r join r.answers a
            where g.topic = :topic and a.choice is not null
              and ((g.first = :player and key(a) = com.joutio.game.valueobject.Seat.FIRST) or (g.second = :player and key(a) = com.joutio.game.valueobject.Seat.SECOND))
            """)
    int countAnsweredQuestions(Association<Player, PlayerIdentifier> player, Association<Topic, TopicIdentifier> topic);

    @Query("select distinct r.imageUrl from Game g join g.rounds r where r.imageUrl in :urls")
    List<String> questionImagesAmong(Collection<String> urls);

    @Query("select distinct g.topicBannerUrl from Game g where g.topicBannerUrl in :urls")
    List<String> bannersAmong(Collection<String> urls);

    @Query("select distinct g.topicPictogramUrl from Game g where g.topicPictogramUrl in :urls")
    List<String> pictogramsAmong(Collection<String> urls);
}
