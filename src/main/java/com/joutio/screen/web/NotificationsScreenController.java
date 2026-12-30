package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.NotificationsScreenService;
import com.joutio.screen.view.NotificationsScreen;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Les notifications, relues à l'ouverture, à chaque page et au signal {@code NOTIFICATIONS}. */
@RestController
@RequiredArgsConstructor
class NotificationsScreenController {

    private final NotificationsScreenService screens;

    @GetMapping("/api/screens/notifications")
    NotificationsScreen notifications(@RequestAttribute PlayerIdentifier me,
                                      @RequestParam(defaultValue = "0") @Min(0) int page,
                                      @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return screens.notifications(me, page, size);
    }
}
