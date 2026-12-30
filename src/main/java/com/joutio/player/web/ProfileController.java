package com.joutio.player.web;

import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.player.service.PlayerService;
import com.joutio.player.valueobject.Banner;
import com.joutio.player.valueobject.Bio;
import com.joutio.player.valueobject.Country;
import com.joutio.player.valueobject.Pseudonym;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me/profile")
@ResponseStatus(HttpStatus.NO_CONTENT)
@RequiredArgsConstructor
class ProfileController {

    record UpdatePlayerPseudonymRequest(@NotNull String pseudonym) {}

    record UpdatePlayerBioRequest(@NotBlank String bio) {}

    record UpdatePlayerCountryRequest(@NotBlank String country) {}

    record UpdatePlayerBannerRequest(@NotBlank String bannerUrl) {}

    private final PlayerService players;

    @PutMapping("/pseudonym")
    void pseudonym(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody UpdatePlayerPseudonymRequest request) {
        players.updatePseudonym(me, new Pseudonym(request.pseudonym()));
    }

    @PutMapping("/bio")
    void bio(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody UpdatePlayerBioRequest request) {
        players.updateBio(me, new Bio(request.bio()));
    }

    @DeleteMapping("/bio")
    void clearBio(@RequestAttribute PlayerIdentifier me) {
        players.updateBio(me, null);
    }

    @PutMapping("/country")
    void country(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody UpdatePlayerCountryRequest request) {
        players.updateCountry(me, new Country(request.country()));
    }

    @DeleteMapping("/country")
    void clearCountry(@RequestAttribute PlayerIdentifier me) {
        players.updateCountry(me, null);
    }

    @PutMapping("/banner")
    void banner(@RequestAttribute PlayerIdentifier me, @Valid @RequestBody UpdatePlayerBannerRequest request) {
        players.updateBanner(me, new Banner(request.bannerUrl()));
    }

    @DeleteMapping("/banner")
    void clearBanner(@RequestAttribute PlayerIdentifier me) {
        players.updateBanner(me, null);
    }
}
