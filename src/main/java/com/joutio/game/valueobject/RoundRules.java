package com.joutio.game.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Le chrono d'une manche et ce que vaut une réponse. */
public record RoundRules(Duration announcement, Duration reading, Duration answering, Duration grace, Duration correction,
                         Duration fastestHuman, Duration fast, int points) implements ValueObject {

    public static final RoundRules STANDARD = new RoundRules(Duration.ofMillis(2400), Duration.ofMillis(2000), Duration.ofMillis(860 + 10_000),
            Duration.ofMillis(1000), Duration.ofMillis(2500), Duration.ofMillis(250), Duration.ofMillis(3000), 10);

    public Instant shownAt(Instant introAt) {
        return introAt.plus(announcement);
    }

    public Instant revealAt(Instant shownAt) {
        return shownAt.plus(reading);
    }

    public Instant answerDeadlineAt(Instant revealedAt) {
        return revealedAt.plus(answering);
    }

    /** La fin du temps de réponse, avec la grâce laissée au réseau. */
    public Instant closesAt(Instant answerDeadlineAt) {
        return answerDeadlineAt.plus(grace);
    }

    /** La manche suivante s'annonce une fois la correction montrée. */
    public Instant nextIntroAt(Instant closedAt) {
        return closedAt.plus(correction);
    }

    /** Le temps du client ne compte que s'il est plausible : jamais plus long que celui du serveur, jamais plus court qu'un humain. */
    public long elapsedMs(@Nullable Long client, long server) {
        long measured = Math.max(0, server);
        return client == null ? measured : Math.min(measured, Math.max(Math.min(fastestHuman.toMillis(), measured), client));
    }

    public boolean tooLong(long elapsedMs) {
        return elapsedMs > answering.toMillis();
    }

    public boolean fast(long elapsedMs) {
        return elapsedMs < fast.toMillis();
    }

    /** Ce que vaut une bonne réponse, hors vitesse : le double à la dernière manche. */
    public int basePoints(boolean last) {
        return last ? 2 * points : points;
    }

    /** Une bonne réponse, plus un bonus de vitesse qui perd un point par seconde. */
    public int points(boolean last, long elapsedMs) {
        int base = basePoints(last);
        return base + (int) (base - Math.min(base, elapsedMs / 1000));
    }
}
