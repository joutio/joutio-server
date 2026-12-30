package com.joutio.screen.web;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;
import com.joutio.player.identifier.PlayerIdentifier;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.constraints.Size;
import com.joutio.screen.service.TopicSearchScreenService;
import com.joutio.screen.view.SearchScreen;

/** La recherche globale. */
@RestController
@RequiredArgsConstructor
class SearchScreenController {

    private final TopicSearchScreenService search;

    @GetMapping("/api/screens/search")
    SearchScreen search(@RequestAttribute PlayerIdentifier me, @RequestParam @Size(min = 2, max = 100) String q) {
        return search.search(me, q);
    }
}
