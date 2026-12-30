package com.joutio.media.valueobject;

import com.joutio.media.identifier.MediaAssetIdentifier;
import org.jmolecules.ddd.types.ValueObject;

/** L'image rendue au joueur qui l'envoie. */
public record UploadedMedia(MediaAssetIdentifier id, String url, String contentType, long sizeBytes, int width, int height) implements ValueObject {}
