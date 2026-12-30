package com.joutio.screen.view;

import com.joutio.topic.identifier.QuestionIdentifier;
import java.util.List;

/** Une question signalée dans la file de modération, avec ses signalements ouverts. */
public record ReportedQuestionItem(QuestionIdentifier questionId, String text, boolean suspended, int openReports, List<ReasonCountItem> reasons) {}
