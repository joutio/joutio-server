package com.joutio.progression.aggregate;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.PossessionEvent.ArticleAcquired;
import com.joutio.progression.identifier.PossessionIdentifier;
import com.joutio.progression.valueobject.Article;
import com.joutio.progression.valueobject.ArticleOrigin;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Un article possédé par un joueur, avec la date de chacune de ses origines. */
@Getter
public class Possession extends AbstractAggregateRoot<Possession> implements AggregateRoot<Possession, PossessionIdentifier> {

    private final PossessionIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private final @Enumerated(EnumType.STRING) Article article;
    private final @ElementCollection @MapKeyEnumerated(EnumType.STRING) @MapKeyColumn(name = "origin") @Column(name = "acquired_at") Map<ArticleOrigin, Instant> origins = new EnumMap<>(ArticleOrigin.class);
    private @Version Long version;

    public Possession(PlayerIdentifier player, Article article, ArticleOrigin origin, Instant now) {
        this.id = new PossessionIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.article = article;
        this.origins.put(origin, now);
        registerEvent(new ArticleAcquired(id, player, article));
    }

    /** Déjà possédé, l'article gagne une origine de plus ; la même origine garde sa première date. */
    public Possession alsoFrom(ArticleOrigin origin, Instant now) {
        origins.putIfAbsent(origin, now);
        return this;
    }
}
