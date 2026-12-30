package com.joutio.topic.repository;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.TopicCategory;
import com.joutio.topic.valueobject.TopicStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Repository;
import org.jmolecules.ddd.integration.AssociationResolver;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface Topics extends Repository<Topic, TopicIdentifier>, AssociationResolver<Topic, TopicIdentifier>, JpaSpecificationExecutor<Topic> {

    Topic save(Topic topic);

    void delete(Topic topic);

    /** La version avance même quand seule l'équipe change. */
    @Lock(LockModeType.OPTIMISTIC_FORCE_INCREMENT)
    Optional<Topic> findForChangeById(TopicIdentifier id);

    @Query(value = """
            select t from Topic t join t.members m
            where m.player = :player
            order by case when m.role = com.joutio.topic.valueobject.TeamRole.WRITER then 1 else 0 end, t.updatedAt desc, t.id.id""",
            countQuery = "select count(t) from Topic t join t.members m where m.player = :player")
    Page<Topic> memberships(Association<Player, PlayerIdentifier> player, Pageable page);

    List<Topic> findByMembersPlayer(Association<Player, PlayerIdentifier> player);

    List<Topic> findByStatus(TopicStatus status);

    List<Topic> findByIdIn(Collection<TopicIdentifier> ids);

    /** « En ce moment » : les sujets publiés les plus joués depuis {@code since}, puis depuis toujours, puis par nom. */
    @Query("""
            select t from Topic t
            left join t.names f on key(f) = com.joutio.shared.valueobject.Language.FR
            left join t.names e on key(e) = com.joutio.shared.valueobject.Language.EN
            where t.status = com.joutio.topic.valueobject.TopicStatus.PUBLISHED
            order by (select count(p) from TopicPlay p where cast(p.topic as java.util.UUID) = t.id.id and p.endedAt > :since) desc,
                t.plays desc, coalesce(f.name, e.name), t.id.id""")
    List<Topic> trending(Instant since, Limit limit);

    /** L'univers seul d'un sujet, pour les compter. */
    interface Categorized {
        TopicCategory getCategory();
    }

    long countByCreatorAndStatus(Association<Player, PlayerIdentifier> creator, TopicStatus status);

    long countByCreatorAndStatusAndOfficialFalse(Association<Player, PlayerIdentifier> creator, TopicStatus status);

    /** Un sujet et l'une de ses images. */
    interface Illustrated {
        String getUrl();

        TopicIdentifier getTopic();
    }

    @Query("select t.bannerUrl as url, t.id as topic from Topic t where t.bannerUrl in :urls")
    List<Illustrated> withBannerAmong(Collection<String> urls);

    @Query("select t.pictogramUrl as url, t.id as topic from Topic t where t.pictogramUrl in :urls")
    List<Illustrated> withPictogramAmong(Collection<String> urls);

    @Query("select t.bannerUrl from Topic t where t.bannerUrl in :urls")
    List<String> bannersAmong(Collection<String> urls);

    @Query("select t.pictogramUrl from Topic t where t.pictogramUrl in :urls")
    List<String> pictogramsAmong(Collection<String> urls);

    @Query("select t.bannerUrl from Topic t where t.bannerUrl in :urls and t.creator <> :except")
    List<String> bannersAmong(Collection<String> urls, Association<Player, PlayerIdentifier> except);

    @Query("select t.pictogramUrl from Topic t where t.pictogramUrl in :urls and t.creator <> :except")
    List<String> pictogramsAmong(Collection<String> urls, Association<Player, PlayerIdentifier> except);
}
