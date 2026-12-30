package com.joutio.topic.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.service.QuestionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** La suspension à la main d'une question, par le staff. */
@RestController
@RequestMapping("/api/admin/questions")
@RequiredArgsConstructor
class AdminQuestionController {

    private final QuestionService questions;

    @PutMapping("/{questionId}/suspension")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void suspend(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId,
                 @Valid @RequestBody SuspendQuestionRequest request) {
        questions.suspend(questionId, me, request.note());
    }

    record SuspendQuestionRequest(@Nullable @Size(max = 500) String note) {}
}
