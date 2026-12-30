package com.joutio.player.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.shared.valueobject.Language;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/settings")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class SettingsController {

    record UpdatePlayerLanguageRequest(@NotNull Language language) {}

    record UpdatePlayerAutoTrainRequest(@NotNull Boolean enabled) {}

    private final PlayerService players;

    @PutMapping("/language")
    void language(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody UpdatePlayerLanguageRequest request) {
        players.updateLanguage(me, request.language());
    }

    @PutMapping("/auto-train")
    void autoTrain(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody UpdatePlayerAutoTrainRequest request) {
        players.updateAutoTrain(me, request.enabled());
    }
}
