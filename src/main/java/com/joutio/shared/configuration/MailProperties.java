package com.joutio.shared.configuration;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param apiKey absente, le message est écrit dans le journal au lieu de partir */
@ConfigurationProperties("joutio.mail")
public record MailProperties(@Nullable String apiKey, String from, String baseUrl) {}
