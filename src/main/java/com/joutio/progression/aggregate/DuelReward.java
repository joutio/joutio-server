package com.joutio.progression.aggregate;

import com.joutio.game.aggregate.Game;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.event.DuelRewardEvent.DuelRecorded;
import com.joutio.progression.identifier.DuelRewardIdentifier;
import com.joutio.progression.valueobject.BadgeRung;
import com.joutio.progression.valueobject.DuelFact;
import com.joutio.topic.valueobject.TitleTier;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.AbstractAggregateRoot;

/** Ce qu'un duel entre humains a rapporté à un joueur. Écrit une fois, jamais modifié : c'est aussi la preuve que le duel est compté. */
@Getter
public class DuelReward extends AbstractAggregateRoot<DuelReward> implements AggregateRoot<DuelReward, DuelRewardIdentifier> {

    private final DuelRewardIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private final Association<Game, GameIdentifier> game;
    private final Association<Player, PlayerIdentifier> opponent;
    private final LocalDate day;
    private final int xp;
    private final int victoryBonus;
    private final int rating;
    private final int ratingChange;
    private final boolean rated;
    private final @Nullable Integer streakDay;
    private final @ElementCollection Set<BadgeRung> badges;
    private final @ElementCollection @Enumerated(EnumType.STRING) @Column(name = "tier") Set<TitleTier> tiers;

    public DuelReward(PlayerIdentifier player, DuelFact duel, int rating, int ratingChange, boolean rated, @Nullable Integer streakDay,
                      Set<BadgeRung> badges, Set<TitleTier> tiers) {
        this.id = new DuelRewardIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
        this.game = Association.forId(duel.game());
        this.opponent = Association.forId(duel.opponent());
        this.day = duel.day();
        this.xp = duel.xp();
        this.victoryBonus = duel.victoryBonus();
        this.rating = rating;
        this.ratingChange = ratingChange;
        this.rated = rated;
        this.streakDay = streakDay;
        this.badges = badges;
        this.tiers = tiers;
        registerEvent(new DuelRecorded(id, player, duel.game()));
    }
}
