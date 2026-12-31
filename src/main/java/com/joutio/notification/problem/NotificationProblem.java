package com.joutio.notification.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'une notification. */
public abstract sealed class NotificationProblem extends Problem {

    private NotificationProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class AnonymousActor extends NotificationProblem {

        public AnonymousActor() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:notification:anonymousActor", "This notification type never keeps its actor");
        }
    }

    public static final class NotRecipient extends NotificationProblem {

        public NotRecipient() {
            super(HttpStatus.FORBIDDEN, "urn:joutio:notification:notRecipient", "Only the recipient can change this notification");
        }
    }
}
