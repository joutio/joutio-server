package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.ShellScreenService;
import com.joutio.screen.view.ShellScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** La coque, relue à l'ouverture de l'application et à son retour au premier plan. */
@RestController
@RequiredArgsConstructor
class ShellScreenController {

    private final ShellScreenService shell;

    @GetMapping("/api/screens/shell")
    ShellScreen shell(@RequestAttribute PlayerIdentifier me) {
        return shell.shell(me);
    }
}
