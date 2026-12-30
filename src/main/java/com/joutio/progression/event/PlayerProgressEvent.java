package com.joutio.progression.event;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.identifier.PlayerProgressIdentifier;
import com.joutio.progression.valueobject.BadgeRung;
import org.jmolecules.event.types.DomainEvent;

public sealed interface PlayerProgressEvent extends DomainEvent {

    PlayerProgressIdentifier progress();

    PlayerIdentifier player();

    record BadgeEarned(PlayerProgressIdentifier progress, PlayerIdentifier player, BadgeRung rung) implements PlayerProgressEvent {}

    /** Le badge d'assiduité bronze ouvre le style d'avatar Micah. */
    record RewardUnlocked(PlayerProgressIdentifier progress, PlayerIdentifier player) implements PlayerProgressEvent {}
}
