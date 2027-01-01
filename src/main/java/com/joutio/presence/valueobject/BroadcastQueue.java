package com.joutio.presence.valueobject;

import java.util.Arrays;
import java.util.Locale;

/** Ce que reçoivent tous les joueurs connectés, à l'identique : un seul envoi, que le courtier remet à chaque appareil. */
public enum BroadcastQueue {

    SEARCHES;

    public static final String SUBSCRIPTIONS = "/topic/";

    public String subscription() {
        return SUBSCRIPTIONS + name().toLowerCase(Locale.ROOT);
    }

    public String address() {
        return "/exchange/amq.direct/" + name().toLowerCase(Locale.ROOT);
    }

    public static BroadcastQueue of(String subscription) {
        return Arrays.stream(values()).filter(it -> it.subscription().equals(subscription)).findFirst().orElseThrow();
    }
}
