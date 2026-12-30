package com.joutio.notification.web;

import com.joutio.notification.service.PushDeviceService;
import com.joutio.notification.valueobject.PushPlatform;
import com.joutio.notification.valueobject.PushToken;
import com.joutio.player.identifier.PlayerIdentifier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Les téléphones du joueur connecté. L'installation est celle que l'app tire à son premier lancement. */
@RestController
@RequestMapping("/api/me/push-devices/{installationId}")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class PushDeviceController {

    private static final String INSTALLATION = "[a-zA-Z0-9-]{16,64}";

    private final PushDeviceService devices;

    record RegisterPushDeviceRequest(@NotNull @Size(max = PushToken.MAX_LENGTH) String token, @NotNull PushPlatform platform) {}

    @PutMapping
    void register(@RequestAttribute PlayerIdentifier me, @PathVariable @Pattern(regexp = INSTALLATION) String installationId,
                  @Valid @RequestBody RegisterPushDeviceRequest request) {
        devices.register(me, installationId, new PushToken(request.token()), request.platform());
    }

    @DeleteMapping
    void unregister(@RequestAttribute PlayerIdentifier me, @PathVariable @Pattern(regexp = INSTALLATION) String installationId) {
        devices.unregister(me, installationId);
    }
}
