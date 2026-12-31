package com.joutio.topic.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Combien de réponses permettent de juger la difficulté d'une question. */
public record QuestionRules(int enoughAnswers) implements ValueObject {

    public static final QuestionRules STANDARD = new QuestionRules(10);

    public boolean judgeable(int answers) {
        return answers >= enoughAnswers;
    }
}
