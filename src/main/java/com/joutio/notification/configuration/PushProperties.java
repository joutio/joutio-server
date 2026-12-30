package com.joutio.notification.configuration;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param enabled     l'envoi sur mobile ; coupé, rien n'est mis en file
 * @param accessToken le jeton d'accès d'Expo, si la sécurité renforcée est activée sur le projet
 */
@ConfigurationProperties("joutio.push.expo")
public record PushProperties(@DefaultValue("false") boolean enabled, @Nullable String accessToken,
                             @DefaultValue("https://exp.host/--/api/v2/push") String baseUrl) {}
