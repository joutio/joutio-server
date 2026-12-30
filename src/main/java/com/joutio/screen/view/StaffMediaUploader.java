package com.joutio.screen.view;

import com.joutio.player.identifier.PlayerIdentifier;
import org.jspecify.annotations.Nullable;

/** Un envoyeur ; sans carte, son compte est supprimé. */
public record StaffMediaUploader(PlayerIdentifier playerId, @Nullable PlayerCard player) {}
