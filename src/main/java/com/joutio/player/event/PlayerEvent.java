package com.joutio.player.event;

import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive au profil et aux réglages d'un joueur. */
public sealed interface PlayerEvent extends DomainEvent {

    PlayerIdentifier player();

    record PlayerPseudonymUpdated(PlayerIdentifier player) implements PlayerEvent {}

    record PlayerBioUpdated(PlayerIdentifier player) implements PlayerEvent {}

    record PlayerCountryUpdated(PlayerIdentifier player) implements PlayerEvent {}

    record PlayerBannerUpdated(PlayerIdentifier player) implements PlayerEvent {}

    record PlayerLanguageUpdated(PlayerIdentifier player) implements PlayerEvent {}

    record PlayerAutoTrainUpdated(PlayerIdentifier player) implements PlayerEvent {}
}
