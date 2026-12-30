package com.joutio.moderation.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Un motif et le nombre de signalements d'un joueur qui le citent. */
public record PlayerReasonCount(PlayerReportReason reason, long count) implements ValueObject {}
