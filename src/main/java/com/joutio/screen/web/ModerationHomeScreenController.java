package com.joutio.screen.web;

import com.joutio.screen.service.ModerationHomeScreenService;
import com.joutio.screen.view.ModerationHomeScreen;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** L'entrée de Modération, dans les apps, relue au signal {@code MODERATION}. */
@RestController
@RequiredArgsConstructor
class ModerationHomeScreenController {

    private final ModerationHomeScreenService screens;

    @GetMapping("/api/admin/screens/moderation")
    ModerationHomeScreen moderationHome() {
        return screens.home();
    }
}
