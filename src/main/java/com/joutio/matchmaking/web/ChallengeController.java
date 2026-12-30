package com.joutio.matchmaking.web;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.matchmaking.identifier.ChallengeIdentifier;
import com.joutio.matchmaking.service.ChallengeService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.topic.identifier.TopicIdentifier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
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
@RequestMapping("/api/challenges")
@RequiredArgsConstructor
class ChallengeController {

    private final ChallengeService challenges;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ChallengeIssued issue(@RequestAttribute PlayerIdentifier me, @RequestBody @Valid IssueChallengeRequest request) {
        return new ChallengeIssued(challenges.issue(me, request.opponentId(), request.topicId(), request.gameId()));
    }

    @PutMapping("/{challengeId}/acceptance")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void accept(@RequestAttribute PlayerIdentifier me, @PathVariable ChallengeIdentifier challengeId) {
        challenges.accept(challengeId, me);
    }

    @PutMapping("/{challengeId}/refusal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decline(@RequestAttribute PlayerIdentifier me, @PathVariable ChallengeIdentifier challengeId) {
        challenges.decline(challengeId, me);
    }

    @PostMapping("/{challengeId}/reminders")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remind(@RequestAttribute PlayerIdentifier me, @PathVariable ChallengeIdentifier challengeId) {
        challenges.remind(challengeId, me);
    }

    @DeleteMapping("/{challengeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(@RequestAttribute PlayerIdentifier me, @PathVariable ChallengeIdentifier challengeId) {
        challenges.cancel(challengeId, me);
    }

    record IssueChallengeRequest(@NotNull TopicIdentifier topicId, @NotNull PlayerIdentifier opponentId, @Nullable GameIdentifier gameId) {}

    record ChallengeIssued(ChallengeIdentifier challengeId) {}
}
