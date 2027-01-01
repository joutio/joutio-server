package com.joutio.presence.configuration;

import com.joutio.identity.identifier.AccountIdentifier;
import com.joutio.identity.service.AccountService;
import com.joutio.player.identifier.PlayerIdentifier;
import com.joutio.presence.service.ConnectionService;
import com.joutio.presence.valueobject.BroadcastQueue;
import com.joutio.presence.valueobject.PlayerQueue;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.messaging.access.intercept.AuthorizationChannelInterceptor;
import org.springframework.security.messaging.access.intercept.MessageMatcherDelegatingAuthorizationManager;
import org.springframework.security.messaging.context.SecurityContextChannelInterceptor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * Une connexion par appareil, qui ne fait que recevoir : un joueur agit par HTTP. Le jeton et le compte sont vérifiés au CONNECT ; ensuite, la seule
 * demande acceptée est l'abonnement à ses propres files et à celles de tous. Les messages passent par un courtier commun à toutes les instances.
 */
@Configuration
@EnableWebSocketMessageBroker
class WebSocketConfiguration implements WebSocketMessageBrokerConfigurer {

    private final JwtDecoder tokens;
    private final JwtAuthenticationConverter callers;
    private final TaskScheduler heartbeats;

    private final AccountService accounts;
    private final ConnectionService connections;
    private final PresenceProperties properties;

    WebSocketConfiguration(JwtDecoder tokens,
                           JwtAuthenticationConverter callers,
                           @Lazy TaskScheduler messageBrokerTaskScheduler,
                           @Lazy AccountService accounts,
                           @Lazy ConnectionService connections,
                           PresenceProperties properties) {
        this.connections = connections;
        this.properties = properties;
        this.accounts = accounts;
        this.tokens = tokens;
        this.callers = callers;
        this.heartbeats = messageBrokerTaskScheduler;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Le registre est à jour avant que les autres écouteurs de connexion le lisent.
        registry.setUserRegistryOrder(Ordered.HIGHEST_PRECEDENCE);
        PresenceProperties.Broker broker = properties.broker();
        registry.enableStompBrokerRelay("/exchange/amq.direct/")
                .setRelayHost(broker.host()).setRelayPort(broker.port())
                .setClientLogin(broker.username()).setClientPasscode(broker.password())
                .setSystemLogin(broker.username()).setSystemPasscode(broker.password())
                .setTaskScheduler(heartbeats);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new TokenInterceptor(), new SecurityContextChannelInterceptor(), new AuthorizationChannelInterceptor(
                MessageMatcherDelegatingAuthorizationManager.builder()
                        .nullDestMatcher().permitAll()
                        .simpSubscribeDestMatchers(Stream.concat(
                                Arrays.stream(PlayerQueue.values()).map(PlayerQueue::subscription),
                                Arrays.stream(BroadcastQueue.values()).map(BroadcastQueue::subscription)).toArray(String[]::new)).authenticated()
                        .anyMessage().denyAll()
                        .build()), new QueueInterceptor());
    }

    private class TokenInterceptor implements ChannelInterceptor {

        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            StompHeaderAccessor frame = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
            if (frame != null && StompCommand.CONNECT.equals(frame.getCommand())) {
                String header = Objects.requireNonNullElse(frame.getFirstNativeHeader(HttpHeaders.AUTHORIZATION), "");
                Jwt token = tokens.decode(header.replaceFirst("(?i)^Bearer ", ""));
                var caller = callers.convert(token);
                UUID account = UUID.fromString(caller.getName());
                requireActive(new AccountIdentifier(account));
                frame.setUser(caller);
                // Avant la réponse au client : son retour compte dès qu'il se croit connecté.
                connections.open(new PlayerIdentifier(account), frame.getSessionId(), token.getExpiresAt());
            }
            return message;
        }

        /** Le jeton reste valable après une suspension ou une suppression. */
        private void requireActive(AccountIdentifier account) {
            if (accounts.find(account).isEmpty() || accounts.suspension(account).isPresent()) {
                throw new AccessDeniedException("This account cannot connect");
            }
        }
    }

    /** L'abonnement, déjà autorisé, vise chez le courtier l'adresse du joueur, ou celle de tous. */
    private static class QueueInterceptor implements ChannelInterceptor {

        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            StompHeaderAccessor frame = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
            if (frame != null && StompCommand.SUBSCRIBE.equals(frame.getCommand())) {
                PlayerIdentifier player = new PlayerIdentifier(UUID.fromString(frame.getUser().getName()));
                String wanted = frame.getDestination();
                frame.setDestination(wanted.startsWith(BroadcastQueue.SUBSCRIPTIONS)
                        ? BroadcastQueue.of(wanted).address()
                        : PlayerQueue.of(wanted).address(player));
            }
            return message;
        }
    }
}
