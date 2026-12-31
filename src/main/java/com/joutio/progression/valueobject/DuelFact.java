package com.joutio.progression.valueobject;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.valueobject.DuelTally;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import java.time.Instant;
import java.time.LocalDate;
import org.jmolecules.ddd.types.ValueObject;

/** Un duel entre humains, vu par un de ses joueurs ; {@code day} est son jour local. */
public record DuelFact(GameIdentifier game, TopicIdentifier topic, PlayerIdentifier opponent, DuelOutcome outcome, DuelTally tally,
                       LocalDate day, Instant endedAt) implements ValueObject {

    public int victoryBonus() {
        return DuelFactRules.STANDARD.victoryBonus(outcome);
    }

    public int xp() {
        return tally.score() + victoryBonus();
    }

    public boolean perfect() {
        return DuelFactRules.STANDARD.perfect(tally.score());
    }
}
