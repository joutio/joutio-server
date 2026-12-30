package com.joutio.topic.valueobject;

import com.joutio.topic.identifier.QuestionIdentifier;

/** Ce qu'une partie apprend d'une question : combien d'humains l'ont vue, combien l'ont réussie. */
public record AnsweredQuestion(QuestionIdentifier question, int answers, int correctAnswers) {}
