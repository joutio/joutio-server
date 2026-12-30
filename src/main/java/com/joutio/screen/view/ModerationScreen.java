package com.joutio.screen.view;

import com.joutio.shared.valueobject.SearchResponse;
import java.util.List;

/** La modération d'un sujet : les questions à valider, de la plus ancienne, et les questions signalées. */
public record ModerationScreen(SearchResponse<ModerationQuestionItem> pending, List<ReportedQuestionItem> reported) {}
