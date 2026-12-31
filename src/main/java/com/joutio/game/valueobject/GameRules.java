package com.joutio.game.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;

/** Le déroulé d'une partie : ses manches, et ce que l'on attend des joueurs et du serveur avant de l'annuler. */
public record GameRules(int rounds, Duration toGetReady, Duration kickoff, Duration interruption, Duration abandonment, Duration departure) implements ValueObject {

    public static final GameRules STANDARD = new GameRules(7, Duration.ofSeconds(5), Duration.ofMillis(1400), Duration.ofSeconds(5), Duration.ofSeconds(90),
            Duration.ofMinutes(1));

    /** Le temps de se dire prêt, chargement compris ; au-delà, la partie est annulée. */
    public Instant readyBefore(Instant createdAt) {
        return createdAt.plus(toGetReady);
    }

    /** Entre le second « prêt » et la première annonce : la fin du face-à-face (1 s) se joue avant l'heure reçue. */
    public Instant firstIntroAt(Instant bothReadyAt) {
        return bothReadyAt.plus(kickoff);
    }

    public boolean last(int round) {
        return round == rounds;
    }

    /** La manche a été coupée par le serveur : elle est rejouée. */
    public boolean interrupted(Duration late) {
        return late.compareTo(interruption) > 0;
    }

    /** Quitter le jeu vaut abandon. Un départ plus ancien, relancé après un échec, ne dit plus rien du joueur. */
    public boolean forfeits(Instant leftAt, Instant now) {
        return leftAt.isAfter(now.minus(departure));
    }

    /** Les joueurs sont partis : la partie est annulée, sans effet sur l'Elo ni l'XP. */
    public boolean abandoned(Duration late) {
        return late.compareTo(abandonment) > 0;
    }
}
