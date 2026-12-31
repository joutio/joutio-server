package com.joutio.shared.problem;

import java.net.URI;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Refus d'une règle du jeu, rendu tel quel au client en ProblemDetail (RFC 9457). Chaque module range les siens dans son paquet {@code problem}. */
public abstract class Problem extends ErrorResponseException {

    protected Problem(HttpStatus status, String type, String detail) {
        this(status, type, detail, Map.of());
    }

    protected Problem(HttpStatus status, String type, String detail, Map<String, Object> context) {
        super(status, ProblemDetail.forStatusAndDetail(status, detail), null);
        setType(URI.create(type));
        getBody().setProperty("context", context);
    }
}
