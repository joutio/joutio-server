package com.joutio.media.event;

import org.jmolecules.event.types.DomainEvent;

/** Ce qui arrive au stockage des images. */
public sealed interface MediaEvent extends DomainEvent {

    record MediaObjectDeleted(String objectKey) implements MediaEvent {}

    /** La purge a supprimé des objets, des lignes, ou les deux. */
    record MediaPurged(int objects, int assets) implements MediaEvent {}
}
