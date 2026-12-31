package com.joutio.progression.event;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.identifier.PlayerStatisticsIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui fait avancer les compteurs d'un joueur en dehors d'un duel. */
public sealed interface PlayerStatisticsEvent extends DomainEvent {

    PlayerStatisticsIdentifier statistics();

    PlayerIdentifier player();

    record FollowerGained(PlayerStatisticsIdentifier statistics, PlayerIdentifier player) implements PlayerStatisticsEvent {}

    record ChallengePlayed(PlayerStatisticsIdentifier statistics, PlayerIdentifier player) implements PlayerStatisticsEvent {}
}
