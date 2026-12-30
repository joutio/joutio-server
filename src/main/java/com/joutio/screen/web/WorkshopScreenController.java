package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.WorkshopScreenService;
import com.joutio.screen.view.SameNameScreen;
import com.joutio.screen.view.TeamCandidatesScreen;
import com.joutio.screen.view.TeamScreen;
import com.joutio.screen.view.WorkshopScreen;
import com.joutio.screen.view.WorkshopTopicScreen;
import com.joutio.topic.identifier.TopicIdentifier;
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

/** Les écrans de l'atelier, relus à l'ouverture et aux signaux {@code WORKSHOP} et {@code ACCOUNT}. */
@RestController
@RequestMapping("/api/screens/workshop")
@RequiredArgsConstructor
class WorkshopScreenController {

    private final WorkshopScreenService workshop;

    @GetMapping
    WorkshopScreen workshop(@RequestAttribute PlayerIdentifier me,
                            @RequestParam(defaultValue = "0") @Min(0) int page,
                            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return workshop.mine(me, page, size);
    }

    @GetMapping("/same-name")
    SameNameScreen sameName(@RequestAttribute PlayerIdentifier me, @RequestParam @Size(min = 3, max = 100) String name) {
        return workshop.sameName(me, name);
    }

    @GetMapping("/{topicId}")
    WorkshopTopicScreen topic(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        return workshop.topic(me, topicId);
    }

    @GetMapping("/{topicId}/team")
    TeamScreen team(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        return workshop.team(me, topicId);
    }

    @GetMapping("/{topicId}/team/candidates")
    TeamCandidatesScreen candidates(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                                    @RequestParam @Size(max = 20) String q) {
        return workshop.candidates(me, topicId, q);
    }
}
