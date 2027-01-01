package com.joutio.screen.web;

import com.joutio.matchmaking.identifier.QuickMatchIdentifier;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.QuickMatchScreenService;
import com.joutio.screen.view.QuickMatchScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** La partie rapide du lecteur. */
@RestController
@RequiredArgsConstructor
class QuickMatchScreenController {

    private final QuickMatchScreenService quickMatches;

    @GetMapping("/api/screens/quick-matches/{quickMatchId}")
    QuickMatchScreen read(@RequestAttribute PlayerIdentifier me, @PathVariable QuickMatchIdentifier quickMatchId) {
        return quickMatches.of(me, quickMatchId);
    }
}
