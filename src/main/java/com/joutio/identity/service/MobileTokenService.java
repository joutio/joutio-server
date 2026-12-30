package com.joutio.identity.service;

import com.joutio.identity.identifier.AccountIdentifier;
import java.security.Principal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.context.AuthorizationServerContext;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.token.DefaultOAuth2TokenContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import org.springframework.transaction.annotation.Transactional;

/** Les jetons d'une app mobile : la connexion se fait dans l'app, sans navigateur ni page intermédiaire. */
@Service
@Transactional
@RequiredArgsConstructor
public class MobileTokenService {

    static final String CLIENT = "mobile";
    private static final AuthorizationGrantType NATIVE = new AuthorizationGrantType("urn:joutio:native");

    private final RegisteredClientRepository clients;
    private final OAuth2TokenGenerator<?> tokens;
    private final OAuth2AuthorizationService authorizations;
    private final AuthorizationServerSettings server;

    public OAuth2Authorization issue(AccountIdentifier account) {
        RegisteredClient client = clients.findByClientId(CLIENT);
        Authentication player = UsernamePasswordAuthenticationToken.authenticated(account.id().toString(), null, List.of());
        // Une liste ordinaire : Spring Security refuse de relire en base une collection immuable du JDK.
        Set<String> scopes = new LinkedHashSet<>(client.getScopes());
        DefaultOAuth2TokenContext.Builder context = DefaultOAuth2TokenContext.builder().registeredClient(client).principal(player)
                .authorizationServerContext(new ServerContext(server)).authorizedScopes(scopes).authorizationGrantType(NATIVE);
        Jwt jwt = (Jwt) tokens.generate(context.tokenType(OAuth2TokenType.ACCESS_TOKEN).build());
        OAuth2AccessToken access = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, jwt.getTokenValue(), jwt.getIssuedAt(), jwt.getExpiresAt(), scopes);
        OAuth2Authorization authorization = OAuth2Authorization.withRegisteredClient(client)
                .principalName(player.getName()).authorizationGrantType(NATIVE).authorizedScopes(scopes).attribute(Principal.class.getName(), player)
                .token(access, metadata -> metadata.put(OAuth2Authorization.Token.CLAIMS_METADATA_NAME, jwt.getClaims()))
                .refreshToken((OAuth2RefreshToken) tokens.generate(context.tokenType(OAuth2TokenType.REFRESH_TOKEN).build()))
                .build();
        authorizations.save(authorization);
        return authorization;
    }

    private record ServerContext(AuthorizationServerSettings settings) implements AuthorizationServerContext {

        @Override
        public String getIssuer() {
            return settings.getIssuer();
        }

        @Override
        public AuthorizationServerSettings getAuthorizationServerSettings() {
            return settings;
        }
    }
}
