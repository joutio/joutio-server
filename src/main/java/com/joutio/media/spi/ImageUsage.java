package com.joutio.media.spi;

import com.joutio.identity.identifier.AccountIdentifier;
import java.util.Collection;

/** Déclarée par media, implémentée par les modules qui affichent des images : media n'en connaît aucun. */
public interface ImageUsage {

    /** Parmi ces adresses, celles que ce module affiche encore, chacune autant de fois qu'il l'affiche. */
    Collection<String> used(Collection<String> urls);

    /**
     * Parmi ces adresses, celles que ce module affichera encore une fois ce compte supprimé : ce qui part avec lui ne compte pas,
     * que ce module l'ait déjà effacé ou non.
     */
    Collection<String> shownWithout(Collection<String> urls, AccountIdentifier leaving);
}
