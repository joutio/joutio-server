package com.joutio.screen.view;

import com.joutio.player.identifier.PlayerIdentifier;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * L'équipement d'un joueur, servi à lui seul : ce qu'il porte et ce qu'il peut faire de chaque style.
 *
 * @param version celle de l'équipement, {@code -1} tant que rien n'a changé
 */
public record PlayerLoadout(PlayerIdentifier playerId, @Nullable PlayerAvatar avatar, @Nullable EquippedTitle title,
                           boolean premium, List<AvatarStyleAccess> styles, long version) {}
