package com.joutio.progression.event;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.identifier.EarnedBadgeIdentifier;
import com.joutio.progression.valueobject.BadgeLevel;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à un badge. */
public sealed interface EarnedBadgeEvent extends DomainEvent {

    record BadgeEarned(EarnedBadgeIdentifier badge, PlayerIdentifier player, BadgeLevel level, Instant earnedAt) implements EarnedBadgeEvent {}
}
