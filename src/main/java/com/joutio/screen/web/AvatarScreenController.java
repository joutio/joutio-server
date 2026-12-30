package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.AvatarScreenService;
import com.joutio.screen.view.AvatarScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/** L'écran Avatar. */
@RestController
@RequiredArgsConstructor
class AvatarScreenController {

    private final AvatarScreenService avatar;

    @GetMapping("/api/screens/avatar")
    AvatarScreen read(@RequestAttribute PlayerIdentifier me) {
        return avatar.of(me);
    }
}
