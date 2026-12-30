package com.joutio.progression.valueobject;

import com.joutio.player.aggregate.Player;
import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.ValueObject;

/** Une ligne d'un classement : un joueur et son XP sur la période. Son rang est sa position dans la liste. */
public record LeaderboardRow(Association<Player, PlayerIdentifier> player, int xp) implements ValueObject {}
