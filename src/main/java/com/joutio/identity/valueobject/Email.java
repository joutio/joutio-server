package com.joutio.identity.valueobject;

import com.joutio.identity.problem.AccountProblem.InvalidEmail;
import java.util.Locale;
import org.jmolecules.ddd.types.ValueObject;

/** Une adresse, sans espaces autour et en minuscules. */
public record Email(String email) implements ValueObject {

    public Email {
        email = email.trim().toLowerCase(Locale.ROOT);
        if (!email.contains("@") || email.startsWith("@") || email.endsWith("@")) {
            throw new InvalidEmail();
        }
    }
}
