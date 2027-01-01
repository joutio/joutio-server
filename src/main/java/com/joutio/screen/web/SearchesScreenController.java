package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.SearchesScreenService;
import com.joutio.screen.view.SearchesScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** Les joueurs qui cherchent un adversaire. */
@RestController
@RequiredArgsConstructor
class SearchesScreenController {

    private final SearchesScreenService searches;

    @GetMapping("/api/screens/searches")
    SearchesScreen searches(@RequestAttribute PlayerIdentifier me) {
        return searches.searches(me);
    }
}
