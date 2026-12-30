package com.joutio.screen.web;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import com.joutio.player.identifier.PlayerIdentifier;
import org.springframework.web.bind.annotation.PathVariable;
import com.joutio.screen.service.TopicScreenService;
import com.joutio.screen.view.TopicScreen;
import com.joutio.topic.identifier.TopicIdentifier;

/** La fiche d'un sujet. */
@RestController
@RequiredArgsConstructor
class TopicScreenController {

    private final TopicScreenService topics;

    @GetMapping("/api/screens/topics/{topicId}")
    TopicScreen topic(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        return topics.of(me, topicId);
    }
}
