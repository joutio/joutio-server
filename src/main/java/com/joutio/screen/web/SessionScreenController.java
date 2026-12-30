package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.SessionScreenService;
import com.joutio.screen.view.SessionScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** L'entrée dans l'application. */
@RestController
@RequiredArgsConstructor
class SessionScreenController {

    private final SessionScreenService session;

    @GetMapping("/api/screens/session")
    SessionScreen session(@RequestAttribute PlayerIdentifier me) {
        return session.session(me);
    }
}
