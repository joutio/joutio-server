package com.joutio.presence.event;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.identifier.VisitIdentifier;
import java.time.Instant;
import org.jmolecules.event.types.DomainEvent;
import org.jspecify.annotations.Nullable;

/** Ce qui arrive à la visite d'un joueur. */
public sealed interface VisitEvent extends DomainEvent {

    VisitIdentifier visit();

    PlayerIdentifier player();

    /** Hors ligne jusque-là ; {@code lastSeenAt} est nul à sa toute première connexion. */
    record PlayerCameOnline(VisitIdentifier visit, PlayerIdentifier player, @Nullable Instant lastSeenAt) implements VisitEvent {}

    /** Plus aucune connexion : la grâce commence. */
    record PlayerDisconnected(VisitIdentifier visit, PlayerIdentifier player) implements VisitEvent {}

    /** De retour avant la fin de la grâce. */
    record PlayerReconnected(VisitIdentifier visit, PlayerIdentifier player) implements VisitEvent {}

    record PlayerWentOffline(VisitIdentifier visit, PlayerIdentifier player, Instant at) implements VisitEvent {}
}
