package com.joutio.player.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.FollowService;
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
@RequestMapping("/api/me/following/{playerId}")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class FollowController {

    private final FollowService follows;

    @PutMapping
    void follow(@RequestAttribute PlayerIdentifier me, @PathVariable PlayerIdentifier playerId) {
        follows.follow(me, playerId);
    }

    @DeleteMapping
    void unfollow(@RequestAttribute PlayerIdentifier me, @PathVariable PlayerIdentifier playerId) {
        follows.unfollow(me, playerId);
    }
}
