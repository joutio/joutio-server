package com.joutio.game.valueobject;

import com.joutio.player.identifier.PlayerIdentifier;
import org.jspecify.annotations.Nullable;

/** Les deux joueurs et leur Elo à la création ; {@code bot} n'est renseigné que si le second est le bot. */
public record Opponents(PlayerIdentifier first, PlayerIdentifier second, int firstRating, int secondRating, @Nullable BotDifficulty bot) {}
