package com.joutio.player.valueobject;

import com.joutio.player.aggregate.Follow;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.data.jpa.domain.Specification;

/**
 * Une liste d'un joueur : le pseudonyme de l'autre contient ce texte, sans casse. Sans tri demandé, les groupes de
 * {@code first} passent d'abord, dans leur ordre, puis tous les autres ; dans chacun, le suivi le plus récent d'abord.
 */
public record FollowFilter(FollowSide side, PlayerIdentifier player, String text, List<Set<PlayerIdentifier>> first) implements ValueObject {

    public FollowFilter {
        first = first.stream().filter(group -> !group.isEmpty()).map(Set::copyOf).toList();
    }

    public FollowFilter(FollowSide side, PlayerIdentifier player, String text) {
        this(side, player, text, List.of());
    }

    public Specification<Follow> of() {
        return (follow, query, criteria) -> {
            if (query.getResultType() == Follow.class) {
                query.orderBy(ordered(follow, criteria));
            }
            Predicate listed = where(follow, criteria, other -> text.isBlank() ? criteria.conjunction() : criteria.exists(named(other, query, criteria)));
            return side == FollowSide.ALL ? criteria.and(listed, criteria.not(criteria.exists(followedBack(follow, query, criteria)))) : listed;
        };
    }

    /** Le joueur est de ce côté du suivi, et l'autre vérifie cette condition. */
    private Predicate where(Root<Follow> follow, CriteriaBuilder criteria, Function<Expression<?>, Predicate> condition) {
        Predicate followed = criteria.and(criteria.equal(follow.get("follower"), Association.forId(player)), condition.apply(follow.get("followed")));
        Predicate follower = criteria.and(criteria.equal(follow.get("followed"), Association.forId(player)), condition.apply(follow.get("follower")));
        return switch (side) {
            case FOLLOWED -> followed;
            case FOLLOWERS -> follower;
            case ALL -> criteria.or(followed, follower);
        };
    }

    /** Le joueur suit en retour celui qui le suit : c'est son propre suivi qui compte. */
    private Subquery<Integer> followedBack(Root<Follow> follow, CriteriaQuery<?> query, CriteriaBuilder criteria) {
        Subquery<Integer> back = query.subquery(Integer.class);
        Root<Follow> mine = back.from(Follow.class);
        return back.select(criteria.literal(1)).where(
                criteria.equal(mine.get("follower"), follow.get("followed")),
                criteria.equal(mine.get("followed"), follow.get("follower")),
                criteria.equal(mine.get("follower"), Association.forId(player)));
    }

    private List<Order> ordered(Root<Follow> follow, CriteriaBuilder criteria) {
        List<Order> orders = new ArrayList<>();
        if (!first.isEmpty()) {
            CriteriaBuilder.Case<Integer> rank = criteria.selectCase();
            for (int i = 0; i < first.size(); i++) {
                List<Association<Player, PlayerIdentifier>> group = first.get(i).stream().map(Association::<Player, PlayerIdentifier>forId).toList();
                rank = rank.when(where(follow, criteria, other -> other.in(group)), i);
            }
            orders.add(criteria.asc(rank.otherwise(first.size())));
        }
        orders.add(criteria.desc(follow.get("since")));
        orders.add(criteria.asc(follow.get("id").get("id")));
        return orders;
    }

    private Subquery<Integer> named(Expression<?> other, CriteriaQuery<?> query, CriteriaBuilder criteria) {
        Subquery<Integer> named = query.subquery(Integer.class);
        Root<Player> player = named.from(Player.class);
        return named.select(criteria.literal(1)).where(
                criteria.equal(other.cast(UUID.class), player.get("id").get("id")),
                criteria.greaterThan(criteria.locate(criteria.lower(player.get("pseudonym").get("pseudonym")), text.strip().toLowerCase()), 0));
    }
}
