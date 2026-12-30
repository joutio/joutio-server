package com.joutio.topic.valueobject;

import com.joutio.shared.valueobject.Language;
import java.util.Map;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/** Une question telle qu'un membre la propose, avant d'exister. */
public record ProposedQuestion(Map<Language, Wording> wordings, Choice correct, @Nullable String imageUrl) implements ValueObject {}
