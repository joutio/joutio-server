package com.joutio.presence.configuration;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param grace        une coupure plus courte ne se voit pas : le client se reconnecte en 1 à 5 s
 * @param silence      sans signe de vie depuis plus longtemps, une instance est tenue pour disparue
 * @param closingDelay le temps laissé aux derniers signaux avant de fermer les connexions d'un compte
 * @param broker       le courtier STOMP que partagent les instances
 */
@ConfigurationProperties("joutio.presence")
public record PresenceProperties(@DefaultValue("10s") Duration grace, @DefaultValue("10s") Duration silence,
                                 @DefaultValue("1s") Duration closingDelay, @DefaultValue Broker broker) {

    public record Broker(@DefaultValue("localhost") String host, @DefaultValue("61613") int port,
                         @DefaultValue("guest") String username, @DefaultValue("guest") String password) {}
}
