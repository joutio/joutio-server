package com.joutio.screen.view;

import com.joutio.player.identifier.PlayerIdentifier;
import org.jspecify.annotations.Nullable;

/** Ce que les envois d'un joueur occupent ; sans carte, son compte est supprimé. */
public record StaffMediaUsage(PlayerIdentifier playerId, @Nullable PlayerCard player, long images, long bytes) {}
