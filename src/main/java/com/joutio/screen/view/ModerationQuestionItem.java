package com.joutio.screen.view;

import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.QuestionAction;
import java.util.Set;

/** Une question à valider. */
public record ModerationQuestionItem(WorkshopQuestionView question, Choice correctAnswer, boolean mine, Set<QuestionAction> actions) {}
