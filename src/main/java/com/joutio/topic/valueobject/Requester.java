package com.joutio.topic.valueobject;

import com.joutio.player.identifier.PlayerIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** Le joueur qui demande une action sur un sujet, avec ce que le sujet ne peut pas savoir de lui. */
public record Requester(PlayerIdentifier player, boolean staff, boolean premium) implements ValueObject {}
