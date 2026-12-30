package com.joutio.progression.valueobject;

import com.joutio.shared.exception.Problem;
import java.util.Map;
import java.util.regex.Pattern;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** Un avatar : un style et ses traits. Seule leur forme est vérifiée, le catalogue des variantes est celui des clients. */
public record Avatar(AvatarStyle style, Map<String, String> traits) implements ValueObject {

    private static final int MAX_TRAITS = 32;
    private static final Pattern NAME = Pattern.compile("^[a-z][A-Za-z0-9]{0,31}$");
    private static final Pattern VALUE = Pattern.compile("^#?[A-Za-z0-9_]{1,32}$");

    public Avatar {
        if (traits.size() > MAX_TRAITS) {
            throw invalid("At most " + MAX_TRAITS + " avatar traits");
        }
        traits.forEach((name, value) -> {
            if (!NAME.matcher(name).matches()) {
                throw invalid("Invalid avatar trait name: " + name);
            }
            if (value == null || !VALUE.matcher(value).matches()) {
                throw invalid("Invalid value for avatar trait " + name);
            }
        });
        traits = Map.copyOf(traits);
    }

    private static Problem invalid(String detail) {
        return new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:profile:avatarTraitsInvalid", detail);
    }
}
