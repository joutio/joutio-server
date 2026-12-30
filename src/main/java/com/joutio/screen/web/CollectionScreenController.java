package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.CollectionScreenService;
import com.joutio.screen.view.CollectionScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** Le Coffre. */
@RestController
@RequiredArgsConstructor
class CollectionScreenController {

    private final CollectionScreenService collection;

    @GetMapping("/api/screens/profile/collection")
    CollectionScreen collection(@RequestAttribute PlayerIdentifier me) {
        return collection.of(me);
    }
}
