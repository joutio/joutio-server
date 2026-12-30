package com.joutio.media.valueobject;

import org.jmolecules.ddd.types.ValueObject;

/** Une image prête à être stockée : réduite, réencodée, avec l'empreinte SHA-256 de son contenu. */
public record NormalizedImage(byte[] content, String contentType, int width, int height, String sha256) implements ValueObject {

    public static final String PNG = "image/png";
    public static final String JPEG = "image/jpeg";

    /** La même image a toujours la même clé, quel que soit le joueur. */
    public String objectKey() {
        return MediaOrigin.UPLOAD.prefix() + sha256.substring(0, 16) + (contentType.equals(PNG) ? ".png" : ".jpg");
    }
}
