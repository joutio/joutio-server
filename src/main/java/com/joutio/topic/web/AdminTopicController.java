package com.joutio.topic.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicService;
import com.joutio.topic.valueobject.ClosureReason;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Ce que le staff seul change d'un sujet : le badge « Officiel », la fermeture et la réouverture. */
@RestController
@RequestMapping("/api/admin/topics")
@RequiredArgsConstructor
class AdminTopicController {

    private final TopicService topics;

    @PutMapping("/{topicId}/official")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void official(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.markOfficial(topicId, me, true);
    }

    @DeleteMapping("/{topicId}/official")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unofficial(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.markOfficial(topicId, me, false);
    }

    @PutMapping("/{topicId}/closure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @Valid @RequestBody CloseTopicRequest request) {
        topics.close(topicId, me, new ClosureReason(request.reason()));
    }

    @DeleteMapping("/{topicId}/closure")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reopen(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        topics.reopen(topicId, me);
    }

    record CloseTopicRequest(@NotBlank @Size(max = 500) String reason) {}
}
