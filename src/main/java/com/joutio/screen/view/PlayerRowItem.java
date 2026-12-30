package com.joutio.screen.view;

/** Un joueur dans une liste : sa carte et sa présence. */
public record PlayerRowItem(PlayerCard player, Presence presence) {

    public enum Presence {ONLINE, IN_ROOM, IN_GAME, OFFLINE}
}
