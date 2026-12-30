package com.joutio.topic.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.QuestionStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.jmolecules.ddd.integration.AssociationResolver;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface Questions extends Repository<Question, QuestionIdentifier>, AssociationResolver<Question, QuestionIdentifier>,
        JpaSpecificationExecutor<Question> {

    Question save(Question question);

    Optional<Question> findById(QuestionIdentifier id);

    List<Question> findByIdIn(Collection<QuestionIdentifier> ids);

    List<Question> findByStatus(QuestionStatus status);

    long countByStatus(QuestionStatus status);

    void delete(Question question);

    long countByTopicAndStatusIn(Association<Topic, TopicIdentifier> topic, Collection<QuestionStatus> statuses);

    long countByTopicAndCreatorAndStatus(Association<Topic, TopicIdentifier> topic, Association<Player, PlayerIdentifier> creator,
                                         QuestionStatus status);

    long countByTopicInAndStatus(Collection<Association<Topic, TopicIdentifier>> topics, QuestionStatus status);

    /** Un sujet, et combien de ses questions ont le statut demandé. */
    interface TopicCount {
        Association<Topic, TopicIdentifier> getTopic();

        long getQuestions();
    }

    /** Un sujet sans question de ce statut est absent. */
    @Query("select q.topic as topic, count(q) as questions from Question q where q.topic in :topics and q.status = :status group by q.topic")
    List<TopicCount> countByTopic(Collection<Association<Topic, TopicIdentifier>> topics, QuestionStatus status);

    /** Le sujet d'une question, et l'image de celle-ci. */
    interface Illustrated {
        String getUrl();

        Association<Topic, TopicIdentifier> getTopic();
    }

    @Query("select q.imageUrl as url, q.topic as topic from Question q where q.imageUrl in :urls")
    List<Illustrated> withImageAmong(Collection<String> urls);

    @Query("select q.imageUrl from Question q where q.imageUrl in :urls")
    List<String> imagesAmong(Collection<String> urls);

    /** Ni les questions de ce joueur, ni celles de ces sujets. */
    @Query("select q.imageUrl from Question q where q.imageUrl in :urls and q.creator <> :creator and q.topic not in :topics")
    List<String> imagesAmong(Collection<String> urls, Association<Player, PlayerIdentifier> creator,
                             Collection<Association<Topic, TopicIdentifier>> topics);

    List<Question> findByTopic(Association<Topic, TopicIdentifier> topic);

    List<Question> findByCreator(Association<Player, PlayerIdentifier> creator);

    List<Question> findByTopicAndStatus(Association<Topic, TopicIdentifier> topic, QuestionStatus status);
}
