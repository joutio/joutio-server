package com.joutio.notification.valueobject;

import com.joutio.notification.problem.PushDeviceProblem.InvalidPushToken;
import java.util.regex.Pattern;
import org.jmolecules.ddd.types.ValueObject;

/** Le jeton Expo d'un appareil, 255 caractères au plus. */
public record PushToken(String token) implements ValueObject {

    public static final int MAX_LENGTH = 255;
    private static final Pattern FORM = Pattern.compile("(?:ExponentPushToken|ExpoPushToken)\\[[A-Za-z0-9_-]+]");

    public PushToken {
        if (token.length() > MAX_LENGTH || !FORM.matcher(token).matches()) {
            throw new InvalidPushToken();
        }
    }
}
