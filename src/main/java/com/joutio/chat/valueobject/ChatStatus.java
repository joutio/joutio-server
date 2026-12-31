package com.joutio.chat.valueobject;

/** Ce qu'un joueur peut faire dans un fil. */
public enum ChatStatus {
    OPEN,
    /** Il a parlé trop de fois de suite : à l'autre de répondre. */
    REPLY_AWAITED,
    /** Trop ancien, ou l'autre n'est plus joignable : le fil se lit encore. */
    ENDED
}
