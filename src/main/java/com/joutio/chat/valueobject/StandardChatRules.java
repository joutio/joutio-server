package com.joutio.chat.valueobject;

import java.time.Duration;
import java.time.Instant;

class StandardChatRules implements ChatRules {

    private static final int IN_A_ROW = 3;
    private static final Duration SILENCE = Duration.ofDays(7);

    @Override
    public boolean replyAwaited(int inARow) {
        return inARow >= IN_A_ROW;
    }

    @Override
    public boolean ended(Instant lastActivityAt, Instant now) {
        return !now.isBefore(lastActivityAt.plus(SILENCE));
    }
}
