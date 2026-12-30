package com.joutio.game.valueobject;

import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.Wording;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** La réponse comptée d'un joueur ; sans {@code choice}, il n'a pas répondu à temps. */
public record Answer(@Nullable @Enumerated(EnumType.STRING) Choice choice, int points, long timeMs) implements ValueObject {}
