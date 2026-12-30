package com.joutio.moderation.repository;

import com.joutio.moderation.aggregate.ContentNotice;
import com.joutio.moderation.identifier.ContentNoticeIdentifier;
import com.joutio.moderation.valueobject.NoticeStatus;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface ContentNotices extends Repository<ContentNotice, ContentNoticeIdentifier> {

    ContentNotice save(ContentNotice notice);

    Optional<ContentNotice> findById(ContentNoticeIdentifier id);

    Page<ContentNotice> findByStatusIn(Collection<NoticeStatus> statuses, Pageable page);

    Page<ContentNotice> findByStatusInAndTopic(Collection<NoticeStatus> statuses, Association<Topic, TopicIdentifier> topic, Pageable page);

    long countByStatus(NoticeStatus status);

    long countByStatusAndTopic(NoticeStatus status, Association<Topic, TopicIdentifier> topic);

    /** Combien de notifications visent un sujet. */
    interface NoticedTopic {
        Association<Topic, TopicIdentifier> getTopic();

        long getNotices();
    }

    /** Un sujet sans notification dans cet état est absent. */
    @Query("select n.topic as topic, count(n) as notices from ContentNotice n where n.status = :status and n.topic is not null group by n.topic")
    List<NoticedTopic> countByTopic(NoticeStatus status);
}
