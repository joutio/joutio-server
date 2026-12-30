package com.joutio.topic.valueobject;

/** Ce qu'un lecteur peut faire d'une question ; {@code EDIT} couvre l'énoncé, la bonne réponse et l'image. */
public enum QuestionAction {EDIT, APPROVE, REJECT, RESUBMIT, SUSPEND, REINSTATE, ARCHIVE, RESTORE, DELETE}
