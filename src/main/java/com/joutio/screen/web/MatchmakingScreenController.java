package com.joutio.screen.web;

import com.joutio.matchmaking.identifier.MatchmakingIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.MatchmakingScreenService;
import com.joutio.screen.view.MatchmakingScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** L'écran d'une recherche d'adversaire. */
@RestController
@RequiredArgsConstructor
class MatchmakingScreenController {

    private final MatchmakingScreenService searches;

    @GetMapping("/api/screens/matchmakings/{matchmakingId}")
    MatchmakingScreen read(@RequestAttribute PlayerIdentifier me, @PathVariable MatchmakingIdentifier matchmakingId) {
        return searches.of(me, matchmakingId);
    }
}
