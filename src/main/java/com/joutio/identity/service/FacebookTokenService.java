package com.joutio.identity.service;

import com.nimbusds.jose.jwk.source.JWKSourceBuilder;
import com.nimbusds.jose.util.DefaultResourceRetriever;
import com.joutio.identity.configuration.IdentityProperties;
import com.joutio.identity.problem.SignInProblem.FacebookEmailMissing;
import com.joutio.identity.problem.SignInProblem.FacebookUnavailable;
import com.joutio.identity.problem.SignInProblem.InvalidFacebookToken;
import com.joutio.identity.valueobject.Email;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Les jetons que le SDK Facebook de l'app mobile remet. Sur iOS, un jeton d'identité (connexion limitée), avec son nonce ; sur
 * Android, un jeton d'accès, que l'on fait vérifier par Facebook.
 */
@Slf4j
@Service
public class FacebookTokenService {

    private static final String ISSUER = "https://www.facebook.com";

    private final String appId;
    private final String appSecret;
    private final NimbusJwtDecoder decoder;
    private final RestClient graph;
    private final JsonMapper json;

    FacebookTokenService(IdentityProperties identity, ClientRegistrationRepository clients, RestClient.Builder http,
                         JsonMapper json) throws MalformedURLException {
        ClientRegistration facebook = clients.findByRegistrationId("facebook");
        this.appId = facebook.getClientId();
        this.appSecret = facebook.getClientSecret();
        this.decoder = NimbusJwtDecoder.withJwkSource(JWKSourceBuilder
                        .create(URI.create(identity.social().facebookKeys()).toURL(), new DefaultResourceRetriever(3_000, 5_000))
                        // Une clé inconnue relit toujours les clés : un jeton faux reste refusé comme tel, jamais « indisponible ».
                        .rateLimited(false)
                        .build())
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(),
                new JwtClaimValidator<Object>(JwtClaimNames.ISS, issuer -> issuer != null && ISSUER.equals(issuer.toString())),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD, audiences -> audiences != null && audiences.contains(appId))));
        this.graph = http.baseUrl(identity.social().facebookGraph()).build();
        this.json = json;
    }

    /** L'adresse du compte Facebook ; le jeton d'identité passe d'abord. */
    public Email verify(@Nullable String idToken, @Nullable String nonce, @Nullable String accessToken) {
        if (StringUtils.hasText(idToken)) {
            return identity(idToken, nonce);
        }
        if (StringUtils.hasText(accessToken)) {
            return access(accessToken);
        }
        throw new InvalidFacebookToken();
    }

    private Email identity(String idToken, @Nullable String nonce) {
        Jwt token;
        try {
            token = decoder.decode(idToken);
        } catch (BadJwtException forged) {
            throw new InvalidFacebookToken();
        } catch (JwtException unreachable) {
            throw new FacebookUnavailable();
        }
        if (!StringUtils.hasText(nonce) || !nonce.equals(token.getClaimAsString("nonce"))) {
            throw new InvalidFacebookToken();
        }
        return email(token.getClaimAsString("email"));
    }

    private Email access(String accessToken) {
        try {
            JsonNode token = read(graph.get()
                    .uri("/debug_token?input_token={token}&access_token={app}", accessToken, appId + "|" + appSecret)
                    .retrieve().body(String.class)).path("data");
            String user = token.path("user_id").asString("");
            if (!token.path("is_valid").asBoolean(false) || !appId.equals(token.path("app_id").asString("")) || user.isEmpty()) {
                throw new InvalidFacebookToken();
            }
            JsonNode profile = read(graph.get()
                    .uri("/me?fields=id,name,email&access_token={token}&appsecret_proof={proof}", accessToken, proof(accessToken))
                    .retrieve().body(String.class));
            if (!user.equals(profile.path("id").asString(""))) {
                throw new InvalidFacebookToken();
            }
            return email(profile.path("email").asString(""));
        } catch (HttpClientErrorException refused) {
            throw new InvalidFacebookToken();
        } catch (RestClientException unreachable) {
            log.warn("Facebook Graph is unavailable: {}", unreachable.getClass().getSimpleName());
            throw new FacebookUnavailable();
        }
    }

    /** Facebook annonce parfois du JSON en {@code text/javascript} : la réponse se lit comme un texte. */
    private JsonNode read(@Nullable String body) {
        if (body == null) {
            throw new InvalidFacebookToken();
        }
        return json.readTree(body);
    }

    private String proof(String accessToken) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(accessToken.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static Email email(@Nullable String email) {
        if (!StringUtils.hasText(email)) {
            throw new FacebookEmailMissing();
        }
        return new Email(email);
    }
}
