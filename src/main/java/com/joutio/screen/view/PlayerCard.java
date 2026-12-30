package com.joutio.screen.view;

import com.joutio.player.identifier.PlayerIdentifier;
import org.jspecify.annotations.Nullable;

/** Un joueur tel qu'un écran le montre : sans avatar, le client affiche ses initiales. */
public record PlayerCard(PlayerIdentifier playerId, String pseudonym, @Nullable PlayerAvatar avatar, boolean premium, boolean suspended) {}
