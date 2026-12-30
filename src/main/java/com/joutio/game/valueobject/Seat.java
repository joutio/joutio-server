package com.joutio.game.valueobject;

/** La place d'un joueur : le bot est toujours second. */
public enum Seat {
    FIRST, SECOND;

    public Seat other() {
        return this == FIRST ? SECOND : FIRST;
    }
}
