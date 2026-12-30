package com.joutio.identity.configuration;

import com.joutio.identity.service.AccountService;
import com.joutio.identity.web.AccountFilter;
import java.time.Duration;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

@Configuration
class SecurityConfiguration {

    @Bean
    SecurityFilterChain api(HttpSecurity http, AccountService accounts, JsonMapper json) throws Exception {
        return http
                .csrf(CsrfConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/public/**", "/go/**", "/.well-known/**", "/ws", "/actuator/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(server -> server.jwt(Customizer.withDefaults()))
                .addFilterAfter(new AccountFilter(accounts, json), BearerTokenAuthenticationFilter.class)
                .build();
    }

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource(IdentityProperties identity) {
        CorsConfiguration browsers = new CorsConfiguration();
        browsers.setAllowedOrigins(identity.allowedOrigins());
        browsers.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        browsers.setAllowedHeaders(List.of("*"));
        browsers.setAllowCredentials(true);
        browsers.setMaxAge(Duration.ofHours(1));
        // Le temps réel s'authentifie au CONNECT STOMP, jamais par un cookie. L'application mobile y envoie comme origine
        // l'adresse du serveur, que Traefik présente en `wss` : la liste des sites la refuserait.
        CorsConfiguration socket = new CorsConfiguration();
        socket.addAllowedOriginPattern("*");
        socket.setAllowedMethods(List.of("GET"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/ws", socket);
        source.registerCorsConfiguration("/**", browsers);
        return source;
    }
}
