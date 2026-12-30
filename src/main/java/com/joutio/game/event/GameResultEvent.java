package com.joutio.game.event;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.identifier.GameResultIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.event.types.DomainEvent;

/** Un joueur ouvre ou quitte le résultat d'un duel ; {@code opponent} est l'autre joueur. */
public sealed interface GameResultEvent extends DomainEvent {

    GameResultIdentifier result();

    GameIdentifier game();

    PlayerIdentifier player();

    PlayerIdentifier opponent();

    record ResultEntered(GameResultIdentifier result, GameIdentifier game, PlayerIdentifier player, PlayerIdentifier opponent) implements GameResultEvent {}

    record ResultLeft(GameResultIdentifier result, GameIdentifier game, PlayerIdentifier player, PlayerIdentifier opponent) implements GameResultEvent {}
}
