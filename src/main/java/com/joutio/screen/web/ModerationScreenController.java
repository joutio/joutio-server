package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import org.jspecify.annotations.Nullable;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.moderation.identifier.QuestionReportIdentifier;
import com.joutio.screen.service.ModerationScreenService;
import com.joutio.screen.view.ModerationScreen;
import com.joutio.screen.view.ModerationSort;
import com.joutio.screen.view.QuestionReportsScreen;

/** La modération d'un atelier, relue aux signaux {@code WORKSHOP}. */
@RestController
@RequestMapping("/api/screens/workshop")
@RequiredArgsConstructor
class ModerationScreenController {

    private final ModerationScreenService screens;

    @GetMapping("/{topicId}/moderation")
    ModerationScreen moderation(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                                @RequestParam(defaultValue = "RECENT") ModerationSort sort,
                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.moderation(me, topicId, sort, page, size);
    }

    @GetMapping("/{topicId}/questions/{questionId}/reports")
    QuestionReportsScreen reports(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                                  @PathVariable QuestionIdentifier questionId) {
        return screens.reports(me, topicId, questionId);
    }

    @GetMapping("/reports/{reportId}")
    QuestionReportsScreen report(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionReportIdentifier reportId) {
        return screens.report(me, reportId);
    }
}
