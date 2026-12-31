package com.joutio.notification.problem;

import com.joutio.shared.problem.Problem;
import org.springframework.http.HttpStatus;

/** Les refus d'un appareil à prévenir. */
public abstract sealed class PushDeviceProblem extends Problem {

    private PushDeviceProblem(HttpStatus status, String type, String detail) {
        super(status, type, detail);
    }

    public static final class InvalidPushToken extends PushDeviceProblem {

        public InvalidPushToken() {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:notification:invalidPushToken", "A push token is an Expo push token of at most 255 characters");
        }
    }
}
