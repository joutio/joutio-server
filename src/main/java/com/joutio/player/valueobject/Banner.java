package com.joutio.player.valueobject;

import com.joutio.player.problem.PlayerProblem.BannerEmpty;
import com.joutio.player.problem.PlayerProblem.BannerTooLong;
import org.jmolecules.ddd.types.ValueObject;

/** L'image large en haut du profil. */
public record Banner(String bannerUrl) implements ValueObject {

    public Banner {
        if (bannerUrl.isBlank()) {
            throw new BannerEmpty();
        }
        if (bannerUrl.length() > 1024) {
            throw new BannerTooLong();
        }
    }
}
