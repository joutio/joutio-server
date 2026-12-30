package com.joutio.game.web;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.game.service.GameResultService;
import com.joutio.player.identifier.PlayerIdentifier;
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
@RequestMapping("/api/games/{gameId}/result/presence")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class GameResultController {

    private final GameResultService results;

    @PutMapping
    void enterResult(@RequestAttribute PlayerIdentifier me, @PathVariable GameIdentifier gameId) {
        results.enter(gameId, me);
    }

    @DeleteMapping
    void leaveResult(@RequestAttribute PlayerIdentifier me, @PathVariable GameIdentifier gameId) {
        results.leave(gameId, me);
    }
}
