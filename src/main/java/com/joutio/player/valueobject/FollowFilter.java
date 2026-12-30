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
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.data.jpa.domain.Specification;

/**
 * Une des deux listes d'un joueur : le pseudonyme de l'autre contient ce texte, sans casse. Sans tri demandé, les groupes de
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
        String mine = side == FollowSide.FOLLOWED ? "follower" : "followed";
        String other = side == FollowSide.FOLLOWED ? "followed" : "follower";
        return (follow, query, criteria) -> {
            if (query.getResultType() == Follow.class) {
                query.orderBy(ordered(follow, follow.get(other), criteria));
            }
            Predicate listed = criteria.equal(follow.get(mine), Association.forId(player));
            return text.isBlank() ? listed : criteria.and(listed, criteria.exists(named(follow.get(other), query, criteria)));
        };
    }

    private List<Order> ordered(Root<Follow> follow, Expression<?> other, CriteriaBuilder criteria) {
        List<Order> orders = new ArrayList<>();
        if (!first.isEmpty()) {
            CriteriaBuilder.Case<Integer> rank = criteria.selectCase();
            for (int i = 0; i < first.size(); i++) {
                rank = rank.when(other.in(first.get(i).stream().map(Association::<Player, PlayerIdentifier>forId).toList()), i);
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
