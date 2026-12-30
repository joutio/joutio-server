package com.joutio.media.web;

import java.net.URI;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** Au-delà de la limite multipart, la requête est refusée avant le contrôleur : elle garde le même refus. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class UploadTooLargeAdvice {

    @ExceptionHandler
    ProblemDetail on(MaxUploadSizeExceededException refused) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE, "The file is too large");
        detail.setType(URI.create("urn:joutio:media:tooLarge"));
        return detail;
    }
}
