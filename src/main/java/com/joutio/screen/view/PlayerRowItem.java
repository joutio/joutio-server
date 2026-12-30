package com.joutio.screen.view;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Un joueur dans une liste : sa carte et sa présence.
 *
 * @param lastSeenAt la fin de sa dernière visite ; absente s'il est en ligne, suspendu, ou n'a jamais été vu partir
 */
public record PlayerRowItem(PlayerCard player, Presence presence, @Nullable Instant lastSeenAt) {

    public enum Presence {ONLINE, IN_ROOM, IN_GAME, OFFLINE}
}
