package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import com.joutio.topic.valueobject.TopicAction;
import com.joutio.topic.valueobject.TopicStatus;
import java.util.Set;

/** Questions : le sujet vu par le lecteur, ses places prises, et les questions qu'il voit. */
public record WorkshopQuestionsScreen(TopicStatus status, Set<TopicAction> actions, QuestionCountItem questions,
                                      SearchResponse<WorkshopQuestionRow> page) {}
