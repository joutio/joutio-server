package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.PlayerScreenService;
import com.joutio.screen.view.PlayerScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** La fiche d'un joueur. */
@RestController
@RequiredArgsConstructor
class PlayerScreenController {

    private final PlayerScreenService player;

    @GetMapping("/api/screens/players/{playerId}")
    PlayerScreen player(@RequestAttribute PlayerIdentifier me, @PathVariable PlayerIdentifier playerId) {
        return player.of(me, playerId);
    }
}
