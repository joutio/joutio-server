package com.joutio.game.valueobject;

import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.Wording;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.jmolecules.ddd.types.ValueObject;

/** Tirée à la création de la partie : ce que le bot répondra et le temps qu'il y mettra. */
public record BotAnswer(@Enumerated(EnumType.STRING) Choice botChoice, long thinkingMs) implements ValueObject {}
