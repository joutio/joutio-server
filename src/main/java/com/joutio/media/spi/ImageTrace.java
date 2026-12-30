package com.joutio.media.spi;

import java.util.Collection;

/**
 * Déclarée par media, implémentée par les modules qui gardent une image telle qu'elle a été montrée : une partie, un signalement.
 * Elle retient la purge des images non utilisées, rien d'autre : le staff peut supprimer l'image, et elle part avec le compte de
 * celui qui l'a envoyée.
 */
public interface ImageTrace {

    /** Parmi ces adresses, celles que ce module garde. */
    Collection<String> kept(Collection<String> urls);
}
