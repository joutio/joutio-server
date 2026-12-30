package com.joutio.notification.web;

import com.joutio.notification.identifier.NotificationIdentifier;
import com.joutio.notification.service.NotificationService;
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

/** La boîte du joueur connecté. */
@RestController
@RequestMapping("/api/me/notifications")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class NotificationController {

    private final NotificationService notifications;

    @PutMapping("/{notificationId}/read")
    void read(@RequestAttribute PlayerIdentifier me, @PathVariable NotificationIdentifier notificationId) {
        notifications.read(notificationId, me);
    }

    @PutMapping("/read")
    void readAll(@RequestAttribute PlayerIdentifier me) {
        notifications.readAll(me);
    }

    @DeleteMapping("/{notificationId}")
    void delete(@RequestAttribute PlayerIdentifier me, @PathVariable NotificationIdentifier notificationId) {
        notifications.delete(notificationId, me);
    }

    @DeleteMapping
    void deleteAll(@RequestAttribute PlayerIdentifier me) {
        notifications.deleteAll(me);
    }
}
