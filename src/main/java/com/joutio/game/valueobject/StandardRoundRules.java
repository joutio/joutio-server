package com.joutio.game.valueobject;

import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

class StandardRoundRules implements RoundRules {

    private static final Duration ANNOUNCEMENT = Duration.ofMillis(2400);
    private static final Duration READING = Duration.ofMillis(2000);
    /** Les quatre réponses apparaissent en 860 ms, puis 10 s pour répondre. */
    private static final Duration ANSWERING = Duration.ofMillis(860 + 10_000);
    private static final Duration NETWORK_GRACE = Duration.ofMillis(1000);
    private static final Duration CORRECTION = Duration.ofMillis(2500);
    private static final Duration FASTEST_HUMAN = Duration.ofMillis(250);
    private static final Duration FAST = Duration.ofMillis(3000);
    private static final int POINTS = 10;

    @Override
    public Duration answering() {
        return ANSWERING;
    }

    @Override
    public Instant shownAt(Instant introAt) {
        return introAt.plus(ANNOUNCEMENT);
    }

    @Override
    public Instant revealAt(Instant shownAt) {
        return shownAt.plus(READING);
    }

    @Override
    public Instant answerDeadlineAt(Instant revealedAt) {
        return revealedAt.plus(ANSWERING);
    }

    @Override
    public Instant closesAt(Instant answerDeadlineAt) {
        return answerDeadlineAt.plus(NETWORK_GRACE);
    }

    @Override
    public Instant nextIntroAt(Instant closedAt) {
        return closedAt.plus(CORRECTION);
    }

    @Override
    public long elapsedMs(@Nullable Long client, long server) {
        long measured = Math.max(0, server);
        return client == null ? measured : Math.min(measured, Math.max(Math.min(FASTEST_HUMAN.toMillis(), measured), client));
    }

    @Override
    public boolean tooLong(long elapsedMs) {
        return elapsedMs > ANSWERING.toMillis();
    }

    @Override
    public boolean fast(long elapsedMs) {
        return elapsedMs < FAST.toMillis();
    }

    @Override
    public int basePoints(boolean last) {
        return last ? 2 * POINTS : POINTS;
    }

    @Override
    public int points(boolean last, long elapsedMs) {
        int base = basePoints(last);
        return base + (int) (base - Math.min(base, elapsedMs / 1000));
    }
}
