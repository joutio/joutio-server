package com.joutio.player.valueobject;

import com.joutio.shared.exception.Problem;
import org.jmolecules.ddd.types.ValueObject;
import org.springframework.http.HttpStatus;

/** L'image large en haut du profil. */
public record Banner(String bannerUrl) implements ValueObject {

    public Banner {
        if (bannerUrl.isBlank()) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:profile:bannerUrlEmpty", "An empty banner is removed, not kept");
        }
        if (bannerUrl.length() > 1024) {
            throw new Problem(HttpStatus.BAD_REQUEST, "urn:joutio:profile:bannerUrlTooLong", "The banner URL must not exceed 1024 characters");
        }
    }
}
