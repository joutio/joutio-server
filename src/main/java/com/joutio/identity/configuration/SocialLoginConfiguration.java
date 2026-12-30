package com.joutio.identity.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

/** La connexion par Google ou Facebook dans un navigateur, et la page de connexion des outils : ouvertes, avec une session. */
@Configuration
class SocialLoginConfiguration {

    @Bean
    @Order(3)
    SecurityFilterChain socialSignIn(HttpSecurity http, AuthenticationSuccessHandler entered, AuthenticationFailureHandler refused) throws Exception {
        return http
                .securityMatcher("/oauth2/authorization/**", "/login/oauth2/**", "/sign-in", "/sign-in/**", "/favicon.svg")
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .oauth2Login(login -> login
                        .userInfoEndpoint(profile -> profile.userService(new FacebookUserService()))
                        .successHandler(entered)
                        .failureHandler(refused))
                .build();
    }
}
