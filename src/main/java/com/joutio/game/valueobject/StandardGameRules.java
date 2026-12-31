package com.joutio.game.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardGameRules implements GameRules {

    private static final int ROUNDS = 7;
    private static final Duration TO_GET_READY = Duration.ofSeconds(5);
    private static final Duration KICKOFF = Duration.ofMillis(1400);
    private static final Duration INTERRUPTION = Duration.ofSeconds(5);
    private static final Duration ABANDONMENT = Duration.ofSeconds(90);
    private static final Duration DEPARTURE = Duration.ofMinutes(1);

    @Override
    public int rounds() {
        return ROUNDS;
    }

    @Override
    public Instant readyBefore(Instant createdAt) {
        return createdAt.plus(TO_GET_READY);
    }

    @Override
    public Instant firstIntroAt(Instant bothReadyAt) {
        return bothReadyAt.plus(KICKOFF);
    }

    @Override
    public boolean last(int round) {
        return round == ROUNDS;
    }

    @Override
    public boolean interrupted(Duration late) {
        return late.compareTo(INTERRUPTION) > 0;
    }

    @Override
    public boolean forfeits(Instant leftAt, Instant now) {
        return leftAt.isAfter(now.minus(DEPARTURE));
    }

    @Override
    public boolean abandoned(Duration late) {
        return late.compareTo(ABANDONMENT) > 0;
    }
}
