package com.joutio.screen.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.screen.service.SettingsScreenService;
import com.joutio.screen.view.BlockedPlayersScreen;
import com.joutio.screen.view.SettingsScreen;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Les Réglages et les joueurs bloqués. */
@RestController
@RequiredArgsConstructor
class SettingsScreenController {

    private final SettingsScreenService settings;

    @GetMapping("/api/screens/settings")
    SettingsScreen settings(@RequestAttribute PlayerIdentifier me) {
        return settings.settings(me);
    }

    @GetMapping("/api/screens/settings/blocked")
    BlockedPlayersScreen blocked(@RequestAttribute PlayerIdentifier me,
                                 @RequestParam(defaultValue = "0") @Min(0) int page,
                                 @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return settings.blocked(me, page, size);
    }
}
