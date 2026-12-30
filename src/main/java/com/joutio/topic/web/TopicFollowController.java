package com.joutio.topic.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicFollowService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/followed-topics/{topicId}")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class TopicFollowController {

    private final TopicFollowService follows;

    @PutMapping
    void follow(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        follows.follow(me, topicId);
    }

    @DeleteMapping
    void unfollow(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        follows.unfollow(me, topicId);
    }
}
