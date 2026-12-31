package com.joutio.game.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Le chrono d'une manche et ce que vaut une réponse. */
public interface RoundRules {

    RoundRules STANDARD = new StandardRoundRules();

    Duration answering();

    Instant shownAt(Instant introAt);

    Instant revealAt(Instant shownAt);

    Instant answerDeadlineAt(Instant revealedAt);

    /** La fin du temps de réponse, avec la grâce laissée au réseau. */
    Instant closesAt(Instant answerDeadlineAt);

    /** La manche suivante s'annonce une fois la correction montrée. */
    Instant nextIntroAt(Instant closedAt);

    /** Le temps du client ne compte que s'il est plausible : jamais plus long que celui du serveur, jamais plus court qu'un humain. */
    long elapsedMs(@Nullable Long client, long server);

    boolean tooLong(long elapsedMs);

    boolean fast(long elapsedMs);

    /** Ce que vaut une bonne réponse, hors vitesse : le double à la dernière manche. */
    int basePoints(boolean last);

    /** Une bonne réponse, plus un bonus de vitesse qui perd un point par seconde. */
    int points(boolean last, long elapsedMs);
}
