package com.joutio.topic.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import com.joutio.topic.service.TopicTeamService;
import com.joutio.topic.valueobject.TeamRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/topics/{topicId}/members")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class TopicTeamController {

    private final TopicTeamService team;

    @PostMapping
    void addMember(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId,
                   @Valid @RequestBody AddTopicMemberRequest request) {
        team.add(topicId, me, request.playerId(), request.role());
    }

    @PutMapping("/{memberId}/role")
    void memberRole(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @PathVariable PlayerIdentifier memberId,
                    @Valid @RequestBody UpdateTopicMemberRoleRequest request) {
        team.changeRole(topicId, me, memberId, request.role());
    }

    @DeleteMapping("/me")
    void leaveTopic(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId) {
        team.leave(topicId, me);
    }

    @DeleteMapping("/{memberId}")
    void removeMember(@RequestAttribute PlayerIdentifier me, @PathVariable TopicIdentifier topicId, @PathVariable PlayerIdentifier memberId) {
        team.remove(topicId, me, memberId);
    }

    record AddTopicMemberRequest(@NotNull PlayerIdentifier playerId, @NotNull TeamRole role) {}

    record UpdateTopicMemberRoleRequest(@NotNull TeamRole role) {}
}
