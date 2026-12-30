package com.joutio.presence.valueobject;

import com.joutio.player.identifier.PlayerIdentifier;
import java.util.Arrays;
import java.util.Locale;

/** Ce qu'un joueur connecté reçoit, une file par genre. */
public enum PlayerQueue {

    FEED, GAMES, NOTIFICATIONS, PRESENCE;

    /** Où un appareil s'abonne : toujours à ses propres files. */
    public static final String SUBSCRIPTIONS = "/user/queue/";

    public String subscription() {
        return SUBSCRIPTIONS + name().toLowerCase(Locale.ROOT);
    }

    /** L'adresse porte le joueur, pas sa connexion : le courtier livre tous ses appareils, quelle que soit leur instance. */
    public String address(PlayerIdentifier player) {
        return "/exchange/amq.direct/" + name().toLowerCase(Locale.ROOT) + "." + player.id();
    }

    public static PlayerQueue of(String subscription) {
        return Arrays.stream(values()).filter(it -> it.subscription().equals(subscription)).findFirst().orElseThrow();
    }
}
