package com.joutio.screen.view;

import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.valueobject.QuestionAction;
import com.joutio.topic.valueobject.QuestionStatus;
import java.util.Set;

/** Une question dans la liste de l'atelier, énoncé dans la langue du lecteur, à défaut en français. */
public record WorkshopQuestionRow(QuestionIdentifier questionId, String text, QuestionStatus status, boolean translated, int openReports,
                                  boolean mine, Set<QuestionAction> actions) {}
