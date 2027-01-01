package com.joutio.progression.aggregate;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.identifier.PlayerRatingIdentifier;
import com.joutio.progression.valueobject.DuelOutcome;
import com.joutio.progression.valueobject.PlayerRatingRules;
import jakarta.persistence.Version;
import java.util.UUID;
import lombok.Getter;
import org.jmolecules.ddd.types.AggregateRoot;
import org.jmolecules.ddd.types.Association;
import org.springframework.data.domain.AbstractAggregateRoot;

/** L'Elo d'un joueur, son sommet et le nombre de duels qui l'ont fait bouger. Un joueur sans duel classé est à l'Elo de départ. */
@Getter
public class PlayerRating extends AbstractAggregateRoot<PlayerRating> implements AggregateRoot<PlayerRating, PlayerRatingIdentifier> {

    private final PlayerRatingIdentifier id;
    private final Association<Player, PlayerIdentifier> player;
    private int rating = PlayerRatingRules.STANDARD.initial();
    private int peakRating = PlayerRatingRules.STANDARD.initial();
    private int ratedGames;
    private @Version Long version;

    public PlayerRating(PlayerIdentifier player) {
        this.id = new PlayerRatingIdentifier(UUID.randomUUID());
        this.player = Association.forId(player);
    }

    /** Ce qu'une victoire rapporterait contre un adversaire à cet Elo. */
    public int gainAgainst(int opponentRating) {
        return PlayerRatingRules.STANDARD.after(rating, opponentRating, DuelOutcome.WIN) - rating;
    }

    /** Compte un duel classé, contre un adversaire à son Elo d'avant le duel. */
    public PlayerRating played(int opponentRating, DuelOutcome outcome) {
        rating = PlayerRatingRules.STANDARD.after(rating, opponentRating, outcome);
        peakRating = Math.max(peakRating, rating);
        ratedGames++;
        return this;
    }
}
