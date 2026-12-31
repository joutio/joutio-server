package com.joutio.progression.event;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.identifier.DuelGainsIdentifier;
import org.jmolecules.event.types.DomainEvent;

public sealed interface DuelGainsEvent extends DomainEvent {

    /** Tout ce que le duel rapporte à ce joueur est compté. */
    record DuelRecorded(DuelGainsIdentifier gains, PlayerIdentifier player, GameIdentifier game) implements DuelGainsEvent {}
}
