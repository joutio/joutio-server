package com.joutio.notification.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus des préférences de notification. */
public abstract sealed class NotificationPreferencesProblem extends Problem {

    private NotificationPreferencesProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class MandatoryCategory extends NotificationPreferencesProblem {

        public MandatoryCategory() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:notification:mandatoryCategory", "This notification category cannot be disabled");
        }
    }
}
