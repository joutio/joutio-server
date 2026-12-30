package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.ClientErrorService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** La télémétrie des apps : leurs erreurs. */
@RestController
@RequiredArgsConstructor
class ClientErrorController {

    private final ClientErrorService errors;

    @PostMapping("/api/telemetry/client-errors")
    @ResponseStatus(HttpStatus.ACCEPTED)
    ResponseEntity<Void> clientError(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody RecordClientErrorRequest request) {
        boolean accepted = errors.record(me, request.type(), request.message(), request.stack(), request.route(),
                request.buildId(), request.source());
        return ResponseEntity.status(accepted ? HttpStatus.ACCEPTED : HttpStatus.TOO_MANY_REQUESTS).build();
    }

    /** Le diagnostic technique seul : ni identité, ni contenu de formulaire. Un diagnostic absent est vide. */
    record RecordClientErrorRequest(@NotBlank @Size(max = 40) String type,
                                    @NotBlank @Size(max = 500) String message,
                                    @Size(max = 4000) String stack,
                                    @Size(max = 120) String route,
                                    @Size(max = 64) String buildId,
                                    @Size(max = 120) String source) {

        RecordClientErrorRequest {
            stack = Objects.requireNonNullElse(stack, "");
            route = Objects.requireNonNullElse(route, "");
            buildId = Objects.requireNonNullElse(buildId, "");
            source = Objects.requireNonNullElse(source, "");
        }
    }
}
