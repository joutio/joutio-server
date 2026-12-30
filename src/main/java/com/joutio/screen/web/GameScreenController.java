package com.joutio.screen.web;

import com.joutio.game.identifier.GameIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.DuelScreenService;
import com.joutio.screen.service.ResultScreenService;
import com.joutio.screen.view.DuelScreen;
import com.joutio.screen.view.ResultScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** Les écrans d'une partie. */
@RestController
@RequiredArgsConstructor
class GameScreenController {

    private final DuelScreenService duels;
    private final ResultScreenService results;

    @GetMapping("/api/screens/games/{gameId}")
    DuelScreen read(@RequestAttribute PlayerIdentifier me, @PathVariable GameIdentifier gameId) {
        return duels.of(me, gameId);
    }

    @GetMapping("/api/screens/games/{gameId}/result")
    ResultScreen result(@RequestAttribute PlayerIdentifier me, @PathVariable GameIdentifier gameId) {
        return results.of(me, gameId);
    }
}
