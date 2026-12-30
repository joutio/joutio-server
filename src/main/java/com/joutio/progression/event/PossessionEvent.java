package com.joutio.progression.event;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.progression.identifier.PossessionIdentifier;
import com.joutio.progression.valueobject.Article;
import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive à ce que possède un joueur. */
public sealed interface PossessionEvent extends DomainEvent {

    PossessionIdentifier possession();

    PlayerIdentifier player();

    record ArticleAcquired(PossessionIdentifier possession, PlayerIdentifier player, Article article) implements PossessionEvent {}
}
