package com.joutio.moderation.repository;

import com.joutio.moderation.aggregate.ReportedQuestion;
import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.moderation.identifier.ReportedQuestionIdentifier;
import com.joutio.moderation.valueobject.ReportStatus;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ReportedQuestions extends Repository<ReportedQuestion, ReportedQuestionIdentifier> {

    ReportedQuestion save(ReportedQuestion reported);

    void delete(ReportedQuestion reported);

    Optional<ReportedQuestion> findByQuestion(Association<Question, QuestionIdentifier> question);

    List<ReportedQuestion> findByTopic(Association<Topic, TopicIdentifier> topic);

    List<ReportedQuestion> findByTopicIn(Collection<Association<Topic, TopicIdentifier>> topics);

    List<ReportedQuestion> findByAuthor(Association<Player, PlayerIdentifier> author);

    @Query("select distinct q from ReportedQuestion q join q.reports r where r.reporter = :reporter")
    List<ReportedQuestion> findByReporter(Association<Player, PlayerIdentifier> reporter);

    @Query("select q from ReportedQuestion q join q.reports r where r.id = :report")
    Optional<ReportedQuestion> findByReport(QuestionReportIdentifier report);

    /** Un sujet, et combien de ses questions ont un signalement dans l'état demandé. */
    interface TopicCount {
        Association<Topic, TopicIdentifier> getTopic();

        long getQuestions();
    }

    /** Un sujet sans signalement dans cet état est absent. */
    @Query("select q.topic as topic, count(distinct q.id) as questions from ReportedQuestion q join q.reports r where r.status = :status group by q.topic")
    List<TopicCount> countByTopic(ReportStatus status);

    @Query("select distinct r.playedImageUrl from ReportedQuestion q join q.reports r where r.playedImageUrl in :urls")
    List<String> playedImagesAmong(Collection<String> urls);
}
