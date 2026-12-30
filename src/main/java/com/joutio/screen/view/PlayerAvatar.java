package com.joutio.screen.view;

import com.joutio.progression.valueobject.Avatar;
import java.util.Map;

/** L'avatar porté par un joueur : son style et ses traits. */
public record PlayerAvatar(Style style, Map<String, String> traits) {

    public enum Style {BASE, MICAH, LORELEI, NOTIONISTS}

    public static PlayerAvatar of(Avatar avatar) {
        return new PlayerAvatar(Style.valueOf(avatar.style().name()), avatar.traits());
    }
}
