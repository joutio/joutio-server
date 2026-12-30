package com.joutio.shared.valueobject;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.joutio.shared.exception.Problem;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;

/** Une langue de Joutio, écrite par son code ({@code fr}, {@code en}) dans le JSON, les chemins et la base. */
public enum Language {
    FR, EN;

    @JsonValue
    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static Language fromCode(String code) {
        return Stream.of(values())
                .filter(language -> language.code().equalsIgnoreCase(code))
                .findFirst()
                .orElseThrow(() -> new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:language:unsupported",
                        "The language '" + code + "' is not supported", Map.of("language", String.valueOf(code))));
    }
}
