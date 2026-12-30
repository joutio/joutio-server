package com.joutio.identity.valueobject;

import com.joutio.shared.exception.Problem;
import java.util.Locale;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** Une adresse, sans espaces autour et en minuscules. */
public record Email(String email) implements ValueObject {

    public Email {
        email = email.trim().toLowerCase(Locale.ROOT);
        if (!email.contains("@") || email.startsWith("@") || email.endsWith("@")) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:user:invalidEmailFormat", "This e-mail address is not valid");
        }
    }
}
