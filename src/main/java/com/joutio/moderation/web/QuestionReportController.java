package com.joutio.moderation.web;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import com.joutio.player.identifier.PlayerIdentifier;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import com.joutio.game.identifier.GameIdentifier;
import com.joutio.moderation.service.QuestionReportService;
import com.joutio.moderation.valueobject.QuestionReportReason;
import com.joutio.moderation.valueobject.QuestionReportReasons;
import com.joutio.moderation.valueobject.ReportComment;
import com.joutio.moderation.valueobject.ReportOutcome;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.QuestionIdentifier;
import java.util.Set;

@RestController
@RequiredArgsConstructor
class QuestionReportController {

    private final QuestionReportService reports;

    @PostMapping("/api/questions/{questionId}/reports")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void report(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId,
                @Valid @RequestBody ReportQuestionRequest request) {
        reports.report(me, questionId, request.gameId(), new QuestionReportReasons(request.reasons()), ReportComment.of(request.comment()),
                request.language());
    }

    @PutMapping("/api/questions/{questionId}/reports/closure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId,
               @Valid @RequestBody CloseOpenQuestionReportsRequest request) {
        reports.close(questionId, me, request.outcome(), request.note());
    }

    record ReportQuestionRequest(@NotNull GameIdentifier gameId, @NotEmpty Set<QuestionReportReason> reasons,
                                 @Nullable @Size(max = ReportComment.MAX_LENGTH) String comment, @NotNull Language language) {

        /** Refusé avant la validation, avec le code que les apps lisent. */
        ReportQuestionRequest {
            new QuestionReportReasons(reasons);
            ReportComment.of(comment);
        }
    }

    record CloseOpenQuestionReportsRequest(@NotNull ReportOutcome outcome, @Nullable @Size(max = 500) String note) {}
}
