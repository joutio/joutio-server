package com.joutio.player.valueobject;

import com.joutio.player.aggregate.Player;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.data.jpa.domain.Specification;

/** Les joueurs cherchés : leur pseudonyme contient le texte, sans tenir compte de la casse. */
public record PlayerFilter(String text) implements ValueObject {

    public PlayerFilter {
        text = text.strip();
    }

    public Specification<Player> of() {
        String pattern = "%" + text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return (player, query, criteria) -> criteria.like(
                criteria.lower(player.get("pseudonym").get("pseudonym")), criteria.lower(criteria.literal(pattern)), '\\');
    }
}
