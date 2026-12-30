package com.joutio.topic.valueobject;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import java.util.List;
import java.util.Map;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * Ce que son créateur a saisi avant d'enregistrer un nouveau sujet. Tout est facultatif : une langue absente, un champ nul
 * ou une liste vide ne renseignent rien.
 */
public record TopicSheet(Map<Language, TopicName> names, Map<Language, TopicDescription> descriptions, @Nullable TopicCategory category,
                         @Nullable String bannerUrl, @Nullable String pictogramUrl, Map<Language, Map<TitleTier, String>> titles,
                         List<ProposedQuestion> questions, Map<PlayerIdentifier, TeamRole> members) implements ValueObject {}
