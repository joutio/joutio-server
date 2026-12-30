package com.joutio.identity.configuration;

import com.joutio.identity.aggregate.Account;
import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.identity.service.SignInService;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.token.DelegatingOAuth2TokenGenerator;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.JwtGenerator;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenGenerator;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;

/** Joutio est son propre serveur d'identité : les apps, Grafana et ArgoCD obtiennent leurs jetons ici. */
@Configuration
class AuthorizationServerConfiguration {

    @Bean
    @Order(1)
    SecurityFilterChain authorizationServer(HttpSecurity http, OAuth2TokenGenerator<?> tokens, RegisteredClientRepository clients,
                                            IdentityProperties identity) throws Exception {
        return http
                .oauth2AuthorizationServer(server -> {
                    http.securityMatcher(server.getEndpointsMatcher());
                    server.oidc(Customizer.withDefaults())
                            .tokenGenerator(tokens)
                            .clientAuthentication(client -> client
                                    .authenticationConverter(new PublicClientRefreshTokenAuthenticationConverter())
                                    .authenticationProvider(new PublicClientRefreshTokenAuthenticationProvider(clients)));
                })
                .cors(Customizer.withDefaults())
                .exceptionHandling(it -> it
                        .defaultAuthenticationEntryPointFor(new ToolSignInEntryPoint(identity.webUrl()), new MediaTypeRequestMatcher(MediaType.TEXT_HTML))
                        .defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), AnyRequestMatcher.INSTANCE))
                .authorizeHttpRequests(it -> it.anyRequest().authenticated())
                .build();
    }

    /** La connexion elle-même : ouverte, avec la session qui mènera à {@code /oauth2/authorize}. */
    @Bean
    @Order(2)
    SecurityFilterChain signIn(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/api/auth/**")
                .csrf(CsrfConfigurer::disable)
                .cors(Customizer.withDefaults())
                .exceptionHandling(it -> it.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(it -> it.requestMatchers("/api/auth/web/resume").authenticated().anyRequest().permitAll())
                .build();
    }

    /** Chaque jeton est refusé si le compte ne peut plus se connecter, renouvellement compris. */
    @Bean
    OAuth2TokenGenerator<?> tokenGenerator(JWKSource<SecurityContext> keys, AccountService accounts, SignInService signIns) {
        JwtGenerator jwt = new JwtGenerator(new NimbusJwtEncoder(keys));
        jwt.setJwtCustomizer(token -> describe(token, accounts));
        return new SignInTokenGenerator(new DelegatingOAuth2TokenGenerator(jwt, new PublicClientRefreshTokenGenerator()), signIns, accounts);
    }

    private static void describe(JwtEncodingContext token, AccountService accounts) {
        accounts.find(new AccountIdentifier(UUID.fromString(token.getPrincipal().getName()))).ifPresent(account -> token.getClaims()
                .claim("email", account.getEmail().email())
                .claim("roles", roles(account)));
    }

    /** Une liste ordinaire : Spring Security refuse de relire en base une liste immuable du JDK. */
    private static List<String> roles(Account account) {
        List<String> roles = new ArrayList<>(List.of("ROLE_USER"));
        if (account.isStaff()) {
            roles.add("ROLE_ADMIN");
        }
        return roles;
    }

    @Bean
    OAuth2AuthorizationService authorizations(JdbcOperations jdbc, RegisteredClientRepository clients) {
        return new JdbcOAuth2AuthorizationService(jdbc, clients);
    }

    /** Sans clé configurée, Spring Boot en tire une au démarrage : c'est voulu en local et dans les tests. */
    @Bean
    @ConditionalOnProperty("joutio.identity.jwk")
    JWKSource<SecurityContext> keys(IdentityProperties identity) throws ParseException {
        return new ImmutableJWKSet<>(JWKSet.parse(identity.jwk()));
    }

    /** Les codes par e-mail et les secrets des clients : BCrypt, et {@code {noop}} pour un secret lu dans l'environnement. */
    @Bean
    PasswordEncoder passwordHashes() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
