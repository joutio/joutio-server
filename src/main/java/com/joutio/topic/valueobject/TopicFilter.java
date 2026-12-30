package com.joutio.topic.valueobject;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.aggregate.Topic;
import com.joutio.topic.aggregate.TopicFollow;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.MapJoin;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.data.jpa.domain.Specification;

/**
 * Ce qu'un joueur cherche dans les sujets publiés : chaque mot de la saisie figure dans un de leurs noms, dans n'importe quel
 * ordre, sans accents ni casse. S'y ajoutent des univers (tous sans aucun) et les sujets parmi lesquels chercher.
 */
public record TopicFilter(TopicScope scope, PlayerIdentifier reader, String text, Set<TopicCategory> categories) implements ValueObject {

    public TopicFilter {
        categories = Set.copyOf(categories);
    }

    public Specification<Topic> of(TopicOrder order) {
        return ofAnyStatus(order).and((topic, _, criteria) -> criteria.equal(topic.get("status"), TopicStatus.PUBLISHED));
    }

    /**
     * La même recherche, brouillons compris. L'ordre est posé ici : le nombre d'abonnés n'est pas un champ du sujet, un
     * {@code Sort} ne sait pas l'écrire.
     */
    Specification<Topic> ofAnyStatus(TopicOrder order) {
        return (topic, query, criteria) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!categories.isEmpty()) {
                predicates.add(topic.get("category").in(categories));
            }
            SearchText.words(text).forEach(word -> predicates.add(criteria.like(topic.get("searchText"), "%" + word + "%")));
            if (scope == TopicScope.MINE) {
                predicates.add(criteria.equal(topic.get("creator"), Association.forId(reader)));
            }
            if (scope == TopicScope.FOLLOWED) {
                Subquery<Integer> followed = query.subquery(Integer.class);
                Root<TopicFollow> follow = followed.from(TopicFollow.class);
                followed.select(criteria.literal(1)).where(
                        about(follow, topic),
                        criteria.equal(follow.get("player"), Association.forId(reader)));
                predicates.add(criteria.exists(followed));
            }
            if (query.getResultType() == Topic.class) {
                query.orderBy(ordered(order, topic, query, criteria));
            }
            return criteria.and(predicates);
        };
    }

    private static List<Order> ordered(TopicOrder order, Root<Topic> topic, CriteriaQuery<?> query, CriteriaBuilder criteria) {
        MapJoin<Topic, Language, TopicName> french = topic.joinMap("names", JoinType.LEFT);
        french.on(criteria.equal(french.key(), Language.FR));
        MapJoin<Topic, Language, TopicName> english = topic.joinMap("names", JoinType.LEFT);
        english.on(criteria.equal(english.key(), Language.EN));
        List<Order> orders = new ArrayList<>();
        switch (order) {
            case POPULAR -> orders.add(criteria.desc(followers(topic, query, criteria)));
            case MOST_PLAYED -> orders.add(criteria.desc(topic.get("plays")));
            // Un sujet jamais publié n'a pas encore de fraîcheur : sa création en tient lieu.
            case RECENT -> orders.add(criteria.desc(criteria.coalesce(topic.get("freshAt"), topic.get("createdAt"))));
            case NAME -> { }
        }
        orders.add(criteria.asc(criteria.coalesce(french.value().<String>get("name"), english.value().<String>get("name"))));
        orders.add(criteria.asc(topic.get("id").get("id")));
        return orders;
    }

    private static Expression<Long> followers(Root<Topic> topic, CriteriaQuery<?> query, CriteriaBuilder criteria) {
        Subquery<Long> followers = query.subquery(Long.class);
        Root<TopicFollow> follow = followers.from(TopicFollow.class);
        return followers.select(criteria.count(follow))
                .where(about(follow, topic));
    }

    /** Le même filtre, sans son choix d'univers. */
    public TopicFilter everyCategory() {
        return new TopicFilter(scope, reader, text, Set.of());
    }

    /** Le lien du suivi est converti en identifiant par la base seule : la jointure le compare en `uuid`. */
    private static Predicate about(Root<TopicFollow> follow, Root<Topic> topic) {
        return follow.get("topic").cast(UUID.class).equalTo(topic.get("id").get("id").as(UUID.class));
    }
}
