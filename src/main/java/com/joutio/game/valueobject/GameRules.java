package com.joutio.game.valueobject;

import java.time.Duration;
import java.time.Instant;

/** Le déroulé d'une partie : ses manches, et ce que l'on attend des joueurs et du serveur avant de l'annuler. */
public interface GameRules {

    GameRules STANDARD = new StandardGameRules();

    int rounds();

    /** Le temps de se dire prêt, chargement compris ; au-delà, la partie est annulée. */
    Instant readyBefore(Instant createdAt);

    /** Entre le second « prêt » et la première annonce : la fin du face-à-face (1 s) se joue avant l'heure reçue. */
    Instant firstIntroAt(Instant bothReadyAt);

    boolean last(int round);

    /** La manche a été coupée par le serveur : elle est rejouée. */
    boolean interrupted(Duration late);

    /** Quitter le jeu vaut abandon. Un départ plus ancien, relancé après un échec, ne dit plus rien du joueur. */
    boolean forfeits(Instant leftAt, Instant now);

    /** Les joueurs sont partis : la partie est annulée, sans effet sur l'Elo ni l'XP. */
    boolean abandoned(Duration late);
}
