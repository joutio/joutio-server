package com.joutio.chat.valueobject;

import java.time.Instant;

/** Ce qui garde un fil agréable : on ne harcèle pas, et il se termine. */
public interface ChatRules {

    ChatRules STANDARD = new StandardChatRules();

    /** Il a envoyé ce nombre de messages de suite : à l'autre de répondre. */
    boolean replyAwaited(int inARow);

    boolean ended(Instant lastActivityAt, Instant now);
}
