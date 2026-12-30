package com.joutio.topic.valueobject;

import com.joutio.topic.aggregate.Question;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

/**
 * La recherche d'un joueur, étendue pour le staff à tous les sujets, brouillons compris ; un critère absent ne filtre rien. Un
 * sujet est à traiter s'il a une question à valider ou s'il est parmi {@code reported}, les sujets que {@code moderation} sait
 * signalés. {@code among} : les seuls sujets où chercher.
 */
public record StaffTopicFilter(TopicFilter search, @Nullable Boolean official, @Nullable TopicStatus status, @Nullable Boolean closed,
                               @Nullable Set<TopicIdentifier> reported, @Nullable Set<TopicIdentifier> among) implements ValueObject {

    public StaffTopicFilter {
        reported = reported == null ? null : Set.copyOf(reported);
        among = among == null ? null : Set.copyOf(among);
    }

    /** Le même filtre, sur les sujets à traiter seulement. */
    public StaffTopicFilter toModerate(Set<TopicIdentifier> reported) {
        return new StaffTopicFilter(search, official, status, closed, reported, among);
    }

    /** Le même filtre, parmi ces sujets seulement. */
    public StaffTopicFilter among(Set<TopicIdentifier> among) {
        return new StaffTopicFilter(search, official, status, closed, reported, among);
    }

    /** Le même filtre, sans son choix d'univers. */
    public StaffTopicFilter everyCategory() {
        return new StaffTopicFilter(search.everyCategory(), official, status, closed, reported, among);
    }

    public Specification<Topic> of(TopicOrder order) {
        return search.ofAnyStatus(order).and((topic, query, criteria) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (official != null) {
                predicates.add(criteria.equal(topic.get("official"), official));
            }
            if (status != null) {
                predicates.add(criteria.equal(topic.get("status"), status));
            }
            if (closed != null) {
                predicates.add(criteria.equal(topic.get("closed"), closed));
            }
            if (reported != null) {
                predicates.add(criteria.or(pending(topic, query, criteria), topic.get("id").in(reported)));
            }
            if (among != null) {
                predicates.add(topic.get("id").in(among));
            }
            return criteria.and(predicates);
        });
    }

    /** Le lien de la question est converti en identifiant par la base seule, comme dans {@link TopicFilter}. */
    private static Predicate pending(Root<Topic> topic, CriteriaQuery<?> query, CriteriaBuilder criteria) {
        Subquery<Integer> pending = query.subquery(Integer.class);
        Root<Question> question = pending.from(Question.class);
        pending.select(criteria.literal(1)).where(
                question.get("topic").cast(UUID.class).equalTo(topic.get("id").get("id").as(UUID.class)),
                criteria.equal(question.get("status"), QuestionStatus.PENDING));
        return criteria.exists(pending);
    }
}
