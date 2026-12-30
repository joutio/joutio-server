package com.joutio.progression.event;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Un salon a mené à une partie. Le module qui prépare les parties l'implémente. */
public interface RoomPlayed extends DomainEvent {

    GameIdentifier game();

    PlayerIdentifier initiator();

    /** Le salon venait d'un défi ou d'une revanche. */
    boolean challenge();
}
