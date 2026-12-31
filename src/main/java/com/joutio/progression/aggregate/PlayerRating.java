package com.joutio.progression.aggregate;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.identifier.PlayerRatingIdentifier;
import com.joutio.progression.valueobject.DuelOutcome;
import jakarta.persistence.Version;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** L'Elo d'un joueur, son sommet et le nombre de duels qui l'ont fait bouger. Un joueur sans duel classé est à {@code INITIAL}. */
@Getter
public class PlayerRating extends AbstractAggregateRoot<PlayerRating> implements AggregateRoot<PlayerRating, PlayerRatingIdentifier> {

    public static final int INITIAL = 200;
    private static final int K = 20;

    private final PlayerRatingIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private int rating = INITIAL;
    private int peakRating = INITIAL;
    private int ratedGames;
    private @Version Long version;

    public PlayerRating(PlayerIdentifier player) {
        this.id = new PlayerRatingIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
    }

    /** Compte un duel classé, contre un adversaire à son Elo d'avant le duel. L'Elo ne descend jamais sous zéro. */
    public PlayerRating played(int opponentRating, DuelOutcome outcome) {
        double expected = 1 / (1 + Math.pow(10, (opponentRating - rating) / 400.0));
        rating = (int) Math.max(0, Math.round(rating + K * (outcome.getElo() - expected)));
        peakRating = Math.max(peakRating, rating);
        ratedGames++;
        return this;
    }
}
