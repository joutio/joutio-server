package com.joutio.screen.configuration;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Les liens de partage {@code go.joutio.com}.
 *
 * @param webUrl         l'app web, ouverte sur ordinateur
 * @param appStoreUrl    la fiche App Store
 * @param androidPackage le paquet du Play Store et des App Links
 * @param appleAppIds    les {@code TEAMID.bundle} déclarés pour les Universal Links
 * @param androidSha256  les empreintes de la clé de signature Android
 * @param defaultImage   l'image d'aperçu sans bannière
 */
@ConfigurationProperties("joutio.share")
public record ShareProperties(String webUrl, String appStoreUrl, String androidPackage, List<String> appleAppIds,
                              List<String> androidSha256, String defaultImage) {

    public String playStoreUrl() {
        return "https://play.google.com/store/apps/details?id=" + androidPackage;
    }
}
