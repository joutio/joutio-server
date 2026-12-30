package com.joutio.media.valueobject;

import java.util.Arrays;

/** D'où vient un objet du stockage, lu dans sa clé. */
public enum MediaOrigin {
    UPLOAD("uploads/"),
    SEED("wikipedia/");

    private final String prefix;

    MediaOrigin(String prefix) {
        this.prefix = prefix;
    }

    /** Une image de départ : celles du seed, et ses pictogrammes. */
    public static boolean holdsSeed(String key) {
        return SEED.holds(key) || key.startsWith("pictogrammes/");
    }

    public String prefix() {
        return prefix;
    }

    public boolean holds(String key) {
        return key.startsWith(prefix);
    }

    /** Le nom de l'origine d'une clé, {@code OTHER} pour ce qui n'est ni un envoi ni une image de départ. */
    public static String labelOf(String key) {
        return Arrays.stream(values()).filter(origin -> origin.holds(key)).map(MediaOrigin::name).findFirst().orElse("OTHER");
    }
}
