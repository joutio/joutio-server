package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.WorkshopQuestionScreenService;
import com.joutio.screen.view.QuestionEditorScreen;
import com.joutio.screen.view.WorkshopQuestionSort;
import com.joutio.screen.view.WorkshopQuestionsScreen;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.valueobject.QuestionFilter;
import com.joutio.topic.valueobject.QuestionStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Les questions d'un atelier, relues aux signaux {@code WORKSHOP}. */
@RestController
@RequestMapping("/api/screens/workshop/{topicId}/questions")
@RequiredArgsConstructor
class WorkshopQuestionScreenController {

    private final WorkshopQuestionScreenService screens;

    @GetMapping
    WorkshopQuestionsScreen questions(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                                      @RequestParam(required = false) @Size(max = 100) String q,
                                      @RequestParam(required = false) QuestionStatus status,
                                      @RequestParam(required = false) Boolean translated,
                                      @RequestParam(required = false) Boolean illustrated,
                                      @RequestParam(required = false) WorkshopQuestionSort sort,
                                      @RequestParam(defaultValue = "0") @Min(0) int page,
                                      @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        QuestionFilter filter = new QuestionFilter(topicId, null, q, status, translated, illustrated);
        return screens.questions(me, filter, topicId, sort == null ? WorkshopQuestionSort.RECENT : sort, page, size);
    }

    @GetMapping("/{questionId}")
    QuestionEditorScreen editor(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                                @PathVariable QuestionIdentifier questionId) {
        return screens.editor(me, topicId, questionId);
    }
}
