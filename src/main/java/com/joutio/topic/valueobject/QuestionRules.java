package com.joutio.topic.valueobject;

/** Combien de réponses permettent de juger la difficulté d'une question. */
public interface QuestionRules {

    QuestionRules STANDARD = new StandardQuestionRules();

    boolean judgeable(int answers);
}
