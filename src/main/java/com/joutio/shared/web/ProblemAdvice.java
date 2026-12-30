package com.joutio.shared.web;

import com.joutio.shared.exception.Problem;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
class ProblemAdvice extends ResponseEntityExceptionHandler {

    /** Une valeur refusée pendant la lecture de la requête garde son refus métier. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception refused, @Nullable Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        if (NestedExceptionUtils.getMostSpecificCause(refused) instanceof Problem problem) {
            return super.handleExceptionInternal(problem, problem.getBody(), headers, problem.getStatusCode(), request);
        }
        return super.handleExceptionInternal(refused, body, headers, status, request);
    }

    @ExceptionHandler
    ProblemDetail on(Exception unexpected) {
        log.error("Erreur inattendue", unexpected);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");
    }
}
