package com.joutio.topic.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.shared.valueobject.Language;
import com.joutio.topic.identifier.QuestionIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.QuestionService;
import com.joutio.topic.valueobject.Choice;
import com.joutio.topic.valueobject.ProposedQuestion;
import com.joutio.topic.valueobject.Wording;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.EnumMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Les questions dans l'atelier. */
@RestController
@RequiredArgsConstructor
class QuestionController {

    private final QuestionService questions;

    @PostMapping("/api/topics/{topicId}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    ResponseEntity<QuestionCreated> create(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                                           @Valid @RequestBody CreateQuestionRequest request) {
        ProposedQuestion proposed = request.proposed();
        QuestionIdentifier question = questions.create(topicId, me, proposed.wordings(), proposed.correct(), proposed.imageUrl());
        URI editor = URI.create("/api/screens/workshop/" + topicId.id() + "/questions/" + question.id());
        return ResponseEntity.created(editor).body(new QuestionCreated(question));
    }

    @PutMapping("/api/questions/{questionId}/contents/{language}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void content(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId, @PathVariable Language language,
                 @Valid @RequestBody UpdateQuestionContentRequest request) {
        questions.reword(questionId, me, language, wording(request.text(), request.answers(), request.imageAlt()));
    }

    @PutMapping("/api/questions/{questionId}/correct-answer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void correctAnswer(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId,
                       @Valid @RequestBody UpdateQuestionCorrectAnswerRequest request) {
        questions.correct(questionId, me, request.correctAnswer());
    }

    @PutMapping("/api/questions/{questionId}/image")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void image(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId,
               @Valid @RequestBody UpdateQuestionImageRequest request) {
        questions.illustrate(questionId, me, request.url());
    }

    @DeleteMapping("/api/questions/{questionId}/image")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void clearImage(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId) {
        questions.illustrate(questionId, me, null);
    }

    @PutMapping("/api/questions/{questionId}/approval")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void approve(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId) {
        questions.approve(questionId, me);
    }

    @PutMapping("/api/questions/{questionId}/rejection")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reject(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId,
                @Valid @RequestBody RejectQuestionRequest request) {
        questions.reject(questionId, me, request.reason());
    }

    @PutMapping("/api/questions/{questionId}/resubmission")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resubmit(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId) {
        questions.resubmit(questionId, me);
    }

    @PutMapping("/api/questions/{questionId}/reinstatement")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reinstate(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId,
                   @Valid @RequestBody ReinstateQuestionRequest request) {
        questions.reinstate(questionId, me);
    }

    @PutMapping("/api/questions/{questionId}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void archive(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId,
                 @Valid @RequestBody ArchiveQuestionRequest request) {
        questions.archive(questionId, me, request.note());
    }

    @DeleteMapping("/api/questions/{questionId}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void restore(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId) {
        questions.restore(questionId, me);
    }

    @DeleteMapping("/api/questions/{questionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@RequestAttribute PlayerIdentifier me, @PathVariable QuestionIdentifier questionId) {
        questions.delete(questionId, me);
    }

    private static Wording wording(String text, Map<Choice, String> answers, @Nullable String imageAlt) {
        return new Wording(text, answers.getOrDefault(Choice.A, ""), answers.getOrDefault(Choice.B, ""),
                answers.getOrDefault(Choice.C, ""), answers.getOrDefault(Choice.D, ""), imageAlt);
    }

    record CreateQuestionRequest(@NotEmpty Map<Language, @Valid QuestionContentInput> contents, @NotNull Choice correctAnswer,
                                 @Nullable @Size(max = 1024) String imageUrl) {

        ProposedQuestion proposed() {
            Map<Language, Wording> wordings = new EnumMap<>(Language.class);
            contents.forEach((language, content) -> wordings.put(language, wording(content.text(), content.answers(), content.imageAlt())));
            return new ProposedQuestion(wordings, correctAnswer, imageUrl);
        }
    }

    record QuestionContentInput(@NotNull @Size(max = 255) String text, @NotNull Map<Choice, String> answers,
                                @Nullable @Size(max = 125) String imageAlt) {}

    record QuestionCreated(QuestionIdentifier questionId) {}

    record UpdateQuestionContentRequest(@NotNull @Size(max = 255) String text, @NotNull Map<Choice, String> answers,
                                        @Nullable @Size(max = 125) String imageAlt) {}

    record UpdateQuestionCorrectAnswerRequest(@NotNull Choice correctAnswer) {}

    record UpdateQuestionImageRequest(@NotBlank @Size(max = 1024) String url) {}

    record RejectQuestionRequest(@NotBlank @Size(max = 500) String reason) {}

    record ReinstateQuestionRequest(@Nullable @Size(max = 500) String note) {}

    record ArchiveQuestionRequest(@Nullable @Size(max = 500) String note) {}
}
