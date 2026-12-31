package com.joutio.shared.problem;

import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;

/** Les refus d'une langue. */
public abstract sealed class LanguageProblem extends Problem {

    private LanguageProblem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, type, detail, context);
    }

    public static final class LanguageUnsupported extends LanguageProblem {

        public LanguageUnsupported(@Nullable String code) {
            super(HttpStatus.BAD_REQUEST, "urn:joutio:language:unsupported", "The language '" + code + "' is not supported",
                    Map.of("language", String.valueOf(code)));
        }
    }
}
