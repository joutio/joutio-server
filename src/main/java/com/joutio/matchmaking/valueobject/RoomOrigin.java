package com.joutio.matchmaking.valueobject;

/** D'où vient un salon ; cela décide du second joueur. */
public enum RoomOrigin {
    SHARED, CHALLENGE, REMATCH, MATCHMAKING, BOT;

    public boolean challenge() {
        return this == CHALLENGE || this == REMATCH;
    }
}
