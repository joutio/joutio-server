package com.joutio.topic.valueobject;

import com.joutio.shared.exception.Problem;
import org.jmolecules.ddd.types.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;

/** Une question et ses quatre réponses dans une langue. */
public record Wording(String text, String a, String b, String c, String d, @Nullable String imageAlt) implements ValueObject {

    public Wording {
        text = text.trim();
        if (text.isEmpty()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:question:textEmpty", "The question text is empty");
        }
        if (text.length() > 255) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:question:textTooLong", "The question text must not exceed 255 characters");
        }
        a = answer(a);
        b = answer(b);
        c = answer(c);
        d = answer(d);
        if (imageAlt != null && imageAlt.isBlank()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:question:imageAltEmpty", "An empty image description is removed, not kept");
        }
        if (imageAlt != null && imageAlt.length() > 125) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:question:imageAltTooLong", "The image description must not exceed 125 characters");
        }
    }

    private static String answer(String answer) {
        if (answer.isBlank()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:question:answersInvalid", "The four answers are required");
        }
        return answer.trim();
    }
}
