package com.joutio.screen.view;

import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.QuestionAction;
import com.joutio.topic.valueobject.QuestionContent;
import com.joutio.topic.valueobject.QuestionStatus;
import com.joutio.topic.valueobject.SuspensionReason;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** L'éditeur d'une question : ses langues, ce que le lecteur peut en faire, et le gel du sujet. */
public record QuestionEditorScreen(QuestionIdentifier questionId, Map<Language, QuestionContent> contents, Choice correctAnswer,
                                   @Nullable String imageUrl, QuestionStatus status, @Nullable String rejectionReason,
                                   @Nullable SuspensionReason suspensionReason, Set<QuestionAction> actions, boolean frozen) {}
