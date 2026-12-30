package com.joutio.identity.configuration;

import com.joutio.identity.valueobject.Email;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param allowedOrigins les sites dont un navigateur peut appeler l'API
 * @param webUrl         l'app web, où renvoyer un visiteur à connecter
 * @param adminEmails    les adresses des comptes staff : la liste fait foi, relue à chaque démarrage
 * @param termsVersion   la version des conditions en vigueur
 * @param social         les adresses de Google et Facebook qui vérifient les jetons de l'app mobile
 * @param jwk            le jeu de clés qui signe les jetons ; absent, une clé est tirée à chaque démarrage
 */
@ConfigurationProperties("joutio.identity")
public record IdentityProperties(List<String> allowedOrigins, String webUrl, @DefaultValue Set<Email> adminEmails, String termsVersion,
                                 @Nullable String jwk, @DefaultValue Codes codes, @DefaultValue Social social) {

    /**
     * @param fixed          un code fixe pour tout le monde, en local seulement
     * @param loadTestDomain les adresses de ce domaine reçoivent {@code loadTestCode}, sans e-mail, le temps d'une campagne de charge
     */
    public record Codes(@Nullable String fixed, @Nullable String loadTestDomain, @Nullable String loadTestCode) {}

    public record Social(@DefaultValue("https://www.googleapis.com/oauth2/v3/certs") String googleKeys,
                         @DefaultValue("https://www.facebook.com/.well-known/oauth/openid/jwks/") String facebookKeys,
                         @DefaultValue("https://graph.facebook.com/v26.0") String facebookGraph) {}
}
