package com.joutio.notification.configuration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Les réglages de l'envoi sur mobile. */
@Configuration
@EnableConfigurationProperties(PushProperties.class)
class PushConfiguration {}
