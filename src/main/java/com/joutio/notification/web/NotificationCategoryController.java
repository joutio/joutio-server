package com.joutio.notification.web;

import com.joutio.notification.service.NotificationPreferencesService;
import com.joutio.notification.valueobject.NotificationCategory;
import com.joutio.player.identifier.PlayerIdentifier;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Les catégories que le joueur connecté reçoit. */
@RestController
@RequestMapping("/api/me/notification-categories/{category}")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class NotificationCategoryController {

    private final NotificationPreferencesService preferences;

    @PutMapping
    void enable(@RequestAttribute PlayerIdentifier me, @PathVariable NotificationCategory category) {
        preferences.enable(me, category);
    }

    @DeleteMapping
    void disable(@RequestAttribute PlayerIdentifier me, @PathVariable NotificationCategory category) {
        preferences.disable(me, category);
    }
}
