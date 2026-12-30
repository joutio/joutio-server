package com.joutio.topic.valueobject;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.aggregate.Question;
import com.joutio.topic.identifier.TopicIdentifier;
import java.util.stream.Stream;
import org.jmolecules.ddd.types.Association;
import org.jmolecules.ddd.types.Identifier;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

/**
 * Ce qu'on cherche dans les questions ; un critère absent ne filtre rien. Chaque mot de la saisie doit figurer dans un
 * énoncé, sans accents ni casse.
 */
public record QuestionFilter(@Nullable TopicIdentifier topic, @Nullable PlayerIdentifier author, @Nullable String text,
                             @Nullable QuestionStatus status, @Nullable Boolean translated,
                             @Nullable Boolean illustrated) implements ValueObject {

    /** Le même filtre, sur les questions de ce joueur seulement. */
    public QuestionFilter writtenBy(PlayerIdentifier player) {
        return new QuestionFilter(topic, player, text, status, translated, illustrated);
    }

    /** Sans statut, tous les statuts, archivées comprises. */
    public Specification<Question> specification() {
        return Specification.allOf(Stream.concat(
                Stream.of(
                        topic == null ? null : is("topic", topic),
                        author == null ? null : is("creator", author),
                        status == null ? null : is("status", status),
                        translated == null ? null : is("translated", translated),
                        illustrated == null ? null : illustrated(illustrated)),
                text == null ? Stream.empty() : SearchText.words(text).map(QuestionFilter::mentions))
                .filter(it -> it != null).toList());
    }

    private static Specification<Question> is(String field, Object value) {
        return (question, query, criteria) -> criteria.equal(question.get(field), value);
    }

    private static Specification<Question> is(String field, Identifier id) {
        return (question, query, criteria) -> criteria.equal(question.get(field), Association.forId(id));
    }

    private static Specification<Question> illustrated(boolean wanted) {
        return (question, query, criteria) -> wanted ? criteria.isNotNull(question.get("imageUrl")) : criteria.isNull(question.get("imageUrl"));
    }

    private static Specification<Question> mentions(String word) {
        return (question, query, criteria) -> criteria.like(question.get("searchText"), "%" + word + "%");
    }
}
