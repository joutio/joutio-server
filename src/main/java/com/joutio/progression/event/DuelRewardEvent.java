package com.joutio.progression.event;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.identifier.DuelRewardIdentifier;
import org.jmolecules.event.types.DomainEvent;

public sealed interface DuelRewardEvent extends DomainEvent {

    /** Tout ce que le duel rapporte à ce joueur est compté. */
    record DuelRecorded(DuelRewardIdentifier reward, PlayerIdentifier player, GameIdentifier game) implements DuelRewardEvent {}
}
