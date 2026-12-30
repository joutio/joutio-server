package com.joutio.screen.view;

import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Le casier d'un joueur, servi à lui seul : ce qu'il porte et ce qu'il peut faire de chaque style.
 *
 * @param version celle du casier, {@code -1} tant que rien n'a changé
 */
public record PlayerLocker(PlayerIdentifier playerId, @Nullable PlayerAvatar avatar, @Nullable EquippedTitle title,
                           boolean premium, List<LockerStylesStyleAccess> styles, long version) {}
