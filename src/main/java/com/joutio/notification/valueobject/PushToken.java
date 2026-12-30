package com.joutio.notification.valueobject;

import com.joutio.shared.exception.Problem;
import java.util.regex.Pattern;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** Le jeton Expo d'un appareil, 255 caractères au plus. */
public record PushToken(String token) implements ValueObject {

    public static final int MAX_LENGTH = 255;
    private static final Pattern FORM = Pattern.compile("(?:ExponentPushToken|ExpoPushToken)\\[[A-Za-z0-9_-]+]");

    public PushToken {
        if (token.length() > MAX_LENGTH || !FORM.matcher(token).matches()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:notification:invalidPushToken",
                    "A push token is an Expo push token of at most 255 characters");
        }
    }
}
