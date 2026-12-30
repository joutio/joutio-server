package com.joutio.topic.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.io.Resource;

/**
 * @param starterFiles les fichiers des sujets de départ, installés au démarrage
 * @param imageBaseUrl l'adresse publique des images que ces fichiers citent
 */
@ConfigurationProperties("joutio.topic")
public record TopicProperties(@DefaultValue Resource[] starterFiles, String imageBaseUrl) {}
